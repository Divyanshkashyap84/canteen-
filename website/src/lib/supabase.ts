import { createClient, type SupabaseClient } from '@supabase/supabase-js';

const supabaseUrl = (import.meta.env.VITE_SUPABASE_URL ?? '').trim();
const supabaseAnonKey = (import.meta.env.VITE_SUPABASE_ANON_KEY ?? '').trim();

export const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL ?? '').trim().replace(/\/+$/, '');
export const REAL_PAYMENTS_ENABLED = (import.meta.env.VITE_REAL_PAYMENTS_ENABLED ?? 'false') === 'true';

export const isSupabaseConfigured = Boolean(supabaseUrl && supabaseAnonKey);
export const isBackendApiConfigured = Boolean(API_BASE_URL && API_BASE_URL.startsWith('https://'));

/**
 * Only initialized when public client-safe Supabase env vars are provided.
 * Never place SUPABASE_SERVICE_ROLE_KEY in this frontend bundle.
 */
export const supabase: SupabaseClient | null = isSupabaseConfigured
  ? createClient(supabaseUrl, supabaseAnonKey)
  : null;
