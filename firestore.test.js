const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const STUDENT_UID = "student_101";
const OTHER_UID = "student_202";
const ADMIN_EMAIL = "divyanshkashyap955@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function baseOrder(uid, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    studentName: "Aarav Patel",
    department: "BCA / CS",
    slotId: "slot_cs_1045",
    slotLabel: "10:45 AM – 11:00 AM",
    itemsSummary: "2x Masala Dosa, 1x Cold Coffee",
    itemCount: 3,
    totalAmountInr: 190,
    paymentMethod: "PAYTM_UPI",
    utrReference: "435678901234",
    receiptHash: "abc123def456",
    layerDuplicateFlag: false,
    layerReconciled: true,
    merchantConfirmed: false,
    paymentState: "UNVERIFIED",
    orderStatus: "SUBMITTED",
    tokenCode: "SU-4821",
    pickupPin: "9304",
    refundState: "NONE",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated users cannot access orders or profiles", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("orders").where("userId", "==", STUDENT_UID).get());
  await assertFails(db.collection("users").doc(STUDENT_UID).get());
  await assertFails(db.collection("menu_items").get());
});

test("Student can create own profile as STUDENT but cannot self-assign OWNER", async () => {
  const db = testEnv.authenticatedContext(STUDENT_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    db.collection("users").doc(STUDENT_UID).set({
      userId: STUDENT_UID,
      displayName: "Aarav Patel",
      department: "BCA / CS",
      role: "STUDENT",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    db.collection("users").doc(OTHER_UID).set({
      userId: OTHER_UID,
      displayName: "Attacker",
      department: "BCA / CS",
      role: "OWNER",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Student order cannot self-confirm merchant payment and stays isolated from other students", async () => {
  const studentDb = testEnv.authenticatedContext(STUDENT_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();

  await assertSucceeds(
    studentDb.collection("orders").doc("ord_101").set(baseOrder(STUDENT_UID))
  );

  await assertFails(
    studentDb.collection("orders").doc("ord_fake").set(
      baseOrder(STUDENT_UID, { paymentState: "CONFIRMED", merchantConfirmed: true })
    )
  );

  await assertSucceeds(
    studentDb.collection("orders").where("userId", "==", STUDENT_UID).get()
  );

  await assertFails(studentDb.collection("orders").get());
  await assertFails(otherDb.collection("orders").doc("ord_101").get());
});

test("Student can request refund on rejected order; Admin can confirm merchant receipt and accept", async () => {
  const studentDb = testEnv.authenticatedContext(STUDENT_UID).firestore();
  const adminDb = testEnv.authenticatedContext("admin_1", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    studentDb.collection("orders").doc("ord_202").set(baseOrder(STUDENT_UID))
  );

  await assertSucceeds(
    adminDb.collection("orders").doc("ord_202").update({
      merchantConfirmed: true,
      paymentState: "CONFIRMED",
      orderStatus: "ACCEPTED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    adminDb.collection("orders").doc("ord_202").update({
      orderStatus: "REJECTED",
      rejectionReason: "Slot closed early",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  await assertSucceeds(
    studentDb.collection("orders").doc("ord_202").update({
      refundState: "REQUESTED",
      refundReason: "Order rejected by canteen",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Slot reservation increments atomically by exactly 1 for students", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("break_slots").doc("slot_cs_1045").set({
      department: "BCA / CS",
      label: "Morning Break",
      windowText: "10:45 AM – 11:00 AM",
      capacity: 10,
      reservedCount: 2,
      slotStatus: "OPEN",
      sortOrder: 1,
      createdAt: now,
      updatedAt: now,
    });
  });

  const studentDb = testEnv.authenticatedContext(STUDENT_UID).firestore();
  await assertSucceeds(
    studentDb.collection("break_slots").doc("slot_cs_1045").update({
      reservedCount: 3,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    studentDb.collection("break_slots").doc("slot_cs_1045").update({
      reservedCount: 1,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  await assertFails(
    studentDb.collection("break_slots").doc("slot_cs_1045").update({
      capacity: 99,
      updatedAt: new Date(Date.now() - 300),
    })
  );
});

test("Spoofed unverified admin email is rejected on menu writes", async () => {
  const spoofDb = testEnv.authenticatedContext("spoof_1", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(
    spoofDb.collection("menu_items").doc("dish_1").set({
      name: "Fake Dish",
      category: "Snacks",
      description: "Unauthorized",
      priceInr: 10,
      prepMinutes: 5,
      imageGroup: "SNACKS",
      vegetarian: true,
      jainAvailable: false,
      bestseller: false,
      available: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});
