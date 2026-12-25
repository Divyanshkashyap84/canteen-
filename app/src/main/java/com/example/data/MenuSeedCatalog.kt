package com.example.data

data class SeedDish(
    val id: String,
    val name: String,
    val category: String,
    val description: String,
    val priceInr: Int,
    val prepMinutes: Int,
    val imageGroup: ImageGroup,
    val variantsJson: String = "",
    val jainAvailable: Boolean = true,
    val bestseller: Boolean = false,
)

data class SeedSlot(
    val id: String,
    val department: String,
    val label: String,
    val windowText: String,
    val sortOrder: Int,
)

/**
 * Exact Swaminarayan University Smart Canteen Master Menu:
 * 14 categories, 77 dishes, 84 priced items/variants, ₹10 to ₹160.
 * Opening hours: 08:00 AM – 05:00 PM · Unlimited pre-orders per pickup slot.
 */
object MenuSeedCatalog {
    val CATEGORIES: List<String> = listOf(
        "Vadapav & Dabeli",
        "Chaat",
        "Chinese",
        "Burgers",
        "Breakfast & Snacks",
        "Pulav",
        "Paratha",
        "Beverages",
        "Maska Bun",
        "Maggi",
        "Puff",
        "French Fries",
        "Momos",
        "Sandwiches",
    )

    // 77 exact dishes (84 priced items & variants) across 14 categories
    val DISHES: List<SeedDish> = listOf(
        // 1. Vadapav & Dabeli (3 dishes -> 10 priced variants)
        SeedDish("vd_01", "Vadapav", "Vadapav & Dabeli", "Spiced golden batata vada served hot in soft pav with garlic & mint chutneys.", 35, 4, ImageGroup.SNACKS, "Oil:0;Butter:+5;Cheese:+20;Mayo:+20", false, true),
        SeedDish("vd_02", "Dabeli", "Vadapav & Dabeli", "Sweet-spicy Kutchi potato mash with roasted peanuts, pomegranate & crunchy sev.", 35, 4, ImageGroup.SNACKS, "Oil:0;Butter:+5;Cheese:+20", true, true),
        SeedDish("vd_03", "Samosa Pav", "Vadapav & Dabeli", "Crispy Punjabi samosa tucked into toasted pav with tangy green chutney.", 40, 4, ImageGroup.SNACKS, "Oil:0;Butter:+5;Cheese:+20", false, false),

        // 2. Chaat (11)
        SeedDish("ch_01", "Bombay Bhel", "Chaat", "Crisp puffed rice tossed with sev, raw mango, peanuts & classic chutneys.", 60, 4, ImageGroup.SNACKS, "", true, true),
        SeedDish("ch_02", "Papdi Chaat", "Chaat", "Crunchy flat puris layered with spiced potato, sweet curd & tangy chutneys.", 60, 4, ImageGroup.SNACKS, "", true, false),
        SeedDish("ch_03", "Dahi Puri", "Chaat", "6 crisp puris crowned with chilled sweetened curd, sev & pomegranate.", 60, 4, ImageGroup.SNACKS, "", true, true),
        SeedDish("ch_04", "Sev Puri", "Chaat", "Flat puris topped with seasoned potato, chutneys & generous nylon sev.", 60, 4, ImageGroup.SNACKS, "", true, false),
        SeedDish("ch_05", "Chutney Puri", "Chaat", "Crispy bite-size puris drizzled with signature green garlic & tamarind chutneys.", 60, 3, ImageGroup.SNACKS, "", true, false),
        SeedDish("ch_06", "Basket Chaat", "Chaat", "Edible crisp potato basket overflowing with sprouts, curd, chutneys & sev.", 60, 5, ImageGroup.SNACKS, "", true, true),
        SeedDish("ch_07", "Cheese Basket Chaat", "Chaat", "Loaded edible basket chaat finished with grated cheese & spicy sev.", 90, 6, ImageGroup.SNACKS, "", true, false),
        SeedDish("ch_08", "Cheese Bombay Bhel", "Chaat", "Signature Bombay bhel upgraded with freshly grated melted cheese.", 90, 5, ImageGroup.SNACKS, "", true, false),
        SeedDish("ch_09", "Cheese Papdi Chaat", "Chaat", "Crisp papdi chaat topped generously with sweet curd & grated cheese.", 90, 5, ImageGroup.SNACKS, "", true, false),
        SeedDish("ch_10", "Samosa Chaat", "Chaat", "Crushed golden samosa smothered in chole, curd, chutneys & crunchy sev.", 50, 4, ImageGroup.SNACKS, "", false, true),
        SeedDish("ch_11", "Kachori Chaat", "Chaat", "Flaky crushed kachori layered with tangy tamarind chutney, curd & masala.", 50, 4, ImageGroup.SNACKS, "", true, false),

        // 3. Chinese (8)
        SeedDish("cn_01", "Manchurian Dry", "Chinese", "Crispy veg balls tossed in smoky ginger-garlic soy glaze & spring onions.", 100, 9, ImageGroup.MEALS, "", false, true),
        SeedDish("cn_02", "Manchurian Gravy", "Chinese", "Golden veg manchurian simmered in rich aromatic Indo-Chinese gravy.", 110, 10, ImageGroup.MEALS, "", false, false),
        SeedDish("cn_03", "Fried Rice", "Chinese", "Wok-tossed basmati rice with crunchy cabbage, carrot, capsicum & soy.", 90, 9, ImageGroup.MEALS, "", false, true),
        SeedDish("cn_04", "Veg Hakka Noodles", "Chinese", "Classic street-style wok-tossed noodles with crisp julienne vegetables.", 90, 9, ImageGroup.MEALS, "", false, true),
        SeedDish("cn_05", "Pasta", "Chinese", "Comforting campus pasta tossed in savory herb tomato-cream sauce.", 90, 10, ImageGroup.MEALS, "", true, false),
        SeedDish("cn_06", "Manchurian Fried Rice", "Chinese", "Power combo plate of wok fried rice tossed with crispy manchurian.", 130, 11, ImageGroup.MEALS, "", false, true),
        SeedDish("cn_07", "Manchurian Noodles", "Chinese", "Hakka noodles tossed together with savory manchurian bites & garlic soy.", 130, 11, ImageGroup.MEALS, "", false, false),
        SeedDish("cn_08", "Paneer Chilli Dry", "Chinese", "Soft cottage cheese cubes stir-fried with peppers, soy & green chilies.", 150, 11, ImageGroup.MEALS, "", false, true),

        // 4. Burgers (4)
        SeedDish("bg_01", "Aloo Tikki Burger", "Burgers", "Crisp spiced potato tikki with creamy mayo inside a toasted sesame bun.", 80, 7, ImageGroup.SNACKS, "", false, true),
        SeedDish("bg_02", "Veg Aloo Tikki Burger", "Burgers", "Aloo tikki stacked with fresh tomato, cucumber, lettuce & signature sauce.", 90, 7, ImageGroup.SNACKS, "", false, false),
        SeedDish("bg_03", "Cheese Aloo Tikki Burger", "Burgers", "Crispy potato patty topped with a warm melted cheese slice & mayo.", 110, 8, ImageGroup.SNACKS, "", false, true),
        SeedDish("bg_04", "Cheese Veg Aloo Tikki Burger", "Burgers", "Fully loaded burger with veggie crunch, herb aloo patty & double cheese.", 130, 8, ImageGroup.SNACKS, "", false, false),

        // 5. Breakfast & Snacks (3)
        SeedDish("bs_01", "Samosa", "Breakfast & Snacks", "Hot flaky golden triangle stuffed with spiced peas & potato (per piece).", 30, 3, ImageGroup.SNACKS, "", false, true),
        SeedDish("bs_02", "Kachori", "Breakfast & Snacks", "Crisp stuffed lentil kachori served warm with tangy chutney (per piece).", 30, 3, ImageGroup.SNACKS, "", true, false),
        SeedDish("bs_03", "Poha", "Breakfast & Snacks", "Light flattened rice breakfast with peanuts, curry leaves & lime (plate).", 30, 4, ImageGroup.SNACKS, "", false, true),

        // 6. Pulav (2)
        SeedDish("pl_01", "Veg Pulav", "Pulav", "Fragrant spiced basmati rice cooked with garden vegetables & butter.", 90, 8, ImageGroup.MEALS, "", true, true),
        SeedDish("pl_02", "Veg Paneer Pulav", "Pulav", "Aromatic vegetable pulav generously studded with golden paneer cubes.", 120, 9, ImageGroup.MEALS, "", true, false),

        // 7. Paratha (5)
        SeedDish("pr_01", "Aloo Paratha", "Paratha", "Whole-wheat flatbread stuffed with spiced mashed potato, curd & pickle.", 90, 10, ImageGroup.MEALS, "", false, true),
        SeedDish("pr_02", "Cheese Paratha", "Paratha", "Flaky golden paratha generously stuffed with gooey melted cheese.", 110, 10, ImageGroup.MEALS, "", true, false),
        SeedDish("pr_03", "Paneer Paratha", "Paratha", "Soft griddled paratha filled with herb-seasoned crumbled paneer.", 110, 10, ImageGroup.MEALS, "", true, true),
        SeedDish("pr_04", "Cheese Aloo Paratha", "Paratha", "Best-of-both spiced potato and melted cheese stuffed paratha.", 130, 11, ImageGroup.MEALS, "", false, false),
        SeedDish("pr_05", "Cheese Paneer Paratha", "Paratha", "Indulgent grilled paratha packed with seasoned paneer & rich cheese.", 150, 11, ImageGroup.MEALS, "", true, true),

        // 8. Beverages (2)
        SeedDish("bv_01", "Tea", "Beverages", "Hot campus masala chai brewed fresh with ginger, cardamom & milk.", 10, 2, ImageGroup.BEVERAGES, "", true, true),
        SeedDish("bv_02", "Coffee", "Beverages", "Rich frothy hot campus coffee blended creamy and aromatic.", 20, 3, ImageGroup.BEVERAGES, "", true, true),

        // 9. Maska Bun (3)
        SeedDish("mb_01", "Butter Maska Bun", "Maska Bun", "Soft warm bakery bun sliced and slathered with whipped salted butter.", 35, 3, ImageGroup.BEVERAGES, "", true, true),
        SeedDish("mb_02", "Jam Maska Bun", "Maska Bun", "Classic buttered maska bun layered with sweet mixed-fruit jam.", 40, 3, ImageGroup.BEVERAGES, "", true, false),
        SeedDish("mb_03", "Chocolate Maska Bun", "Maska Bun", "Warm buttered bun generously filled with rich melted chocolate spread.", 50, 3, ImageGroup.BEVERAGES, "", true, true),

        // 10. Maggi (6)
        SeedDish("mg_01", "Plain Maggi", "Maggi", "Piping hot classic masala noodles cooked fresh to break-time perfection.", 50, 6, ImageGroup.MEALS, "", true, true),
        SeedDish("mg_02", "Butter Maggi", "Maggi", "Signature Maggi finished with a melting dollop of rich golden butter.", 60, 6, ImageGroup.MEALS, "", true, false),
        SeedDish("mg_03", "Veg Maggi", "Maggi", "Comforting Maggi tossed with sweet corn, capsicum, carrot & peas.", 60, 7, ImageGroup.MEALS, "", true, false),
        SeedDish("mg_04", "Double Masala Maggi", "Maggi", "Extra punchy Maggi simmered with double signature spice seasoning.", 60, 6, ImageGroup.MEALS, "", true, true),
        SeedDish("mg_05", "Cheese Maggi", "Maggi", "Hot creamy Maggi noodles blanketed with generous grated cheese.", 70, 7, ImageGroup.MEALS, "", true, false),
        SeedDish("mg_06", "Veg Cheese Maggi", "Maggi", "Loaded veggie Maggi topped off with rich melted cheddar cheese.", 90, 8, ImageGroup.MEALS, "", true, true),

        // 11. Puff (6)
        SeedDish("pf_01", "Regular Puff", "Puff", "Freshly baked crisp flaky pastry filled with spiced potato masala.", 25, 2, ImageGroup.SNACKS, "", false, true),
        SeedDish("pf_02", "Butter Puff", "Puff", "Warm masala puff finished with rich melted butter inside and out.", 30, 3, ImageGroup.SNACKS, "", false, false),
        SeedDish("pf_03", "Masala Sev Puff", "Puff", "Flaky puff split open with tangy chutney, spicy masala & crunchy sev.", 35, 3, ImageGroup.SNACKS, "", false, true),
        SeedDish("pf_04", "Cheese Puff", "Puff", "Crisp baked puff generously stuffed with melted cheese & herbs.", 50, 4, ImageGroup.SNACKS, "", false, false),
        SeedDish("pf_05", "Mayo Puff", "Puff", "Warm spicy puff layered with creamy eggless garlic mayonnaise.", 55, 4, ImageGroup.SNACKS, "", false, false),
        SeedDish("pf_06", "Cheese Mayo Puff", "Puff", "Ultimate loaded puff combining creamy mayo and melted cheese.", 70, 4, ImageGroup.SNACKS, "", false, true),

        // 12. French Fries (4)
        SeedDish("ff_01", "French Fries", "French Fries", "Crispy golden potato batons lightly tossed in flaky sea salt.", 90, 6, ImageGroup.SNACKS, "", true, true),
        SeedDish("ff_02", "Peri Peri French Fries", "French Fries", "Fresh golden fries dusted heavily with zesty fiery peri-peri spice.", 100, 6, ImageGroup.SNACKS, "", true, true),
        SeedDish("ff_03", "Cheese French Fries", "French Fries", "Warm crispy fries drizzled generously with silky melted cheese sauce.", 120, 7, ImageGroup.SNACKS, "", true, false),
        SeedDish("ff_04", "Cheese Peri Peri Fries", "French Fries", "Fiery peri-peri seasoned fries loaded with rich warm cheese sauce.", 130, 7, ImageGroup.SNACKS, "", true, false),

        // 13. Momos (2)
        SeedDish("mm_01", "Fried Momos", "Momos", "Crisp golden vegetable dumplings served with fiery red garlic dip.", 90, 8, ImageGroup.SNACKS, "", false, true),
        SeedDish("mm_02", "Fried Peri Peri Momos", "Momos", "Crispy fried veg momos tossed hot in smoky peri-peri seasoning.", 100, 8, ImageGroup.SNACKS, "", false, true),

        // 14. Sandwiches (18)
        SeedDish("sw_01", "Bread Butter", "Sandwiches", "Soft fresh white bread generously layered with creamy salted butter.", 35, 3, ImageGroup.HERO, "", true, false),
        SeedDish("sw_02", "Jam Sandwich", "Sandwiches", "Sweet mixed-fruit jam and butter nestled between soft bread slices.", 35, 3, ImageGroup.HERO, "", true, false),
        SeedDish("sw_03", "Chutney Sandwich", "Sandwiches", "Zesty campus green mint-coriander chutney smeared over buttered bread.", 40, 3, ImageGroup.HERO, "", true, false),
        SeedDish("sw_04", "Sing Sev Sandwich", "Sandwiches", "Crunchy spiced peanuts & fine sev layered with mint chutney.", 40, 4, ImageGroup.HERO, "", true, false),
        SeedDish("sw_05", "Butter Toast", "Sandwiches", "Crisp golden toasted bread finished with generous melted butter.", 40, 4, ImageGroup.HERO, "", true, false),
        SeedDish("sw_06", "Jam Toast", "Sandwiches", "Warm crunchy buttered toast glazed with sweet mixed-fruit jam.", 40, 4, ImageGroup.HERO, "", true, false),
        SeedDish("sw_07", "Chocolate Sandwich", "Sandwiches", "Warm grilled sandwich bursting with rich melted chocolate spread.", 50, 5, ImageGroup.HERO, "", true, true),
        SeedDish("sw_08", "Aloo Matar Grill Sandwich", "Sandwiches", "Golden grilled sandwich stuffed with spiced potato & green peas.", 60, 7, ImageGroup.HERO, "", false, true),
        SeedDish("sw_09", "Veg Sandwich", "Sandwiches", "Classic fresh cucumber, tomato, potato & capsicum with green chutney.", 60, 6, ImageGroup.HERO, "", false, false),
        SeedDish("sw_10", "Aloo Matar Veg Sandwich", "Sandwiches", "Crispy layered grill combining aloo matar masala with crisp veggies.", 70, 8, ImageGroup.HERO, "", false, false),
        SeedDish("sw_11", "Cheese Grill Sandwich", "Sandwiches", "Crisp butter-grilled bread oozing melted cheese & sandwich masala.", 80, 7, ImageGroup.HERO, "", true, true),
        SeedDish("sw_12", "Club Grill Sandwich", "Sandwiches", "Triple-decker crisp club sandwich packed with spiced veggies & chutneys.", 100, 9, ImageGroup.HERO, "", false, false),
        SeedDish("sw_13", "Cheese Aloo Matar Sandwich", "Sandwiches", "Grilled aloo matar sandwich loaded with warm melted cheese.", 90, 8, ImageGroup.HERO, "", false, false),
        SeedDish("sw_14", "Cheese Veg Sandwich", "Sandwiches", "Fresh layered vegetable sandwich upgraded with rich grated cheese.", 100, 8, ImageGroup.HERO, "", false, false),
        SeedDish("sw_15", "Cheese Chilli Toast Sandwich", "Sandwiches", "Spicy green chili, capsicum & bubbling melted cheese pressed golden.", 110, 8, ImageGroup.HERO, "", true, true),
        SeedDish("sw_16", "3-in-1 Grill Sandwich", "Sandwiches", "Triple-layer signature filling with chutney, masala aloo & veggies.", 130, 10, ImageGroup.HERO, "", false, false),
        SeedDish("sw_17", "Cheese Club Grill Sandwich", "Sandwiches", "Loaded triple-decker club grill stacked with melted cheese layers.", 130, 10, ImageGroup.HERO, "", false, true),
        SeedDish("sw_18", "Cheese 3-in-1 Sandwich", "Sandwiches", "Our grandest triple-layered grill sandwich packed with extra cheese.", 160, 11, ImageGroup.HERO, "", false, true),
    )

    val DEFAULT_SLOTS: List<SeedSlot> = listOf(
        SeedSlot("slot_0830", "All Departments", "Morning Opener", "08:30 AM – 09:00 AM", 1),
        SeedSlot("slot_0930", "All Departments", "First Break", "09:30 AM – 10:00 AM", 2),
        SeedSlot("slot_1030", "Computer Engineering", "Morning Break", "10:30 AM – 10:45 AM", 3),
        SeedSlot("slot_1045", "BCA / CS", "Lab Break", "10:45 AM – 11:00 AM", 4),
        SeedSlot("slot_1130", "All Departments", "Mid-Morning Break", "11:30 AM – 12:00 PM", 5),
        SeedSlot("slot_1200", "All Departments", "Lunch Wave 1", "12:00 PM – 12:30 PM", 6),
        SeedSlot("slot_1230", "All Departments", "Lunch Wave 2", "12:30 PM – 01:00 PM", 7),
        SeedSlot("slot_1330", "Pharmacy", "Afternoon Lunch", "01:30 PM – 02:00 PM", 8),
        SeedSlot("slot_1500", "Management", "Chai Break", "03:00 PM – 03:30 PM", 9),
        SeedSlot("slot_1630", "All Departments", "Evening Express", "04:30 PM – 05:00 PM", 10),
    )
}
