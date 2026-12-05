import { createClient, type Client } from '@libsql/client'

let client: Client | undefined
let schemaPromise: Promise<void> | undefined

function getClient() {
  if (!process.env.TURSO_DATABASE_URL || !process.env.TURSO_AUTH_TOKEN) {
    throw new Error('Turso is not configured. Set TURSO_DATABASE_URL and TURSO_AUTH_TOKEN.')
  }
  client ??= createClient({ url: process.env.TURSO_DATABASE_URL, authToken: process.env.TURSO_AUTH_TOKEN })
  return client
}

export async function db() {
  const database = getClient()
  schemaPromise ??= database.batch([
    `CREATE TABLE IF NOT EXISTS accounts (id TEXT PRIMARY KEY, name TEXT NOT NULL, email TEXT NOT NULL UNIQUE, password_hash TEXT NOT NULL, created_at TEXT NOT NULL)`,
    `CREATE TABLE IF NOT EXISTS sessions (token_hash TEXT PRIMARY KEY, account_id TEXT NOT NULL, expires_at TEXT NOT NULL, created_at TEXT NOT NULL, FOREIGN KEY (account_id) REFERENCES accounts(id) ON DELETE CASCADE)`,
    `CREATE TABLE IF NOT EXISTS api_keys (id TEXT PRIMARY KEY, account_id TEXT NOT NULL, key_prefix TEXT NOT NULL, key_hash TEXT NOT NULL UNIQUE, label TEXT NOT NULL, created_at TEXT NOT NULL, revoked_at TEXT, FOREIGN KEY (account_id) REFERENCES accounts(id) ON DELETE CASCADE)`,
    `CREATE TABLE IF NOT EXISTS webhooks (id TEXT PRIMARY KEY, account_id TEXT NOT NULL, url TEXT NOT NULL, secret_hash TEXT NOT NULL, secret_ciphertext TEXT, events TEXT NOT NULL, active INTEGER NOT NULL DEFAULT 1, created_at TEXT NOT NULL, updated_at TEXT NOT NULL, FOREIGN KEY (account_id) REFERENCES accounts(id) ON DELETE CASCADE)`,
    `CREATE INDEX IF NOT EXISTS sessions_account_idx ON sessions(account_id)`,
    `CREATE INDEX IF NOT EXISTS api_keys_account_idx ON api_keys(account_id)`,
    `CREATE INDEX IF NOT EXISTS webhooks_account_idx ON webhooks(account_id)`,
  ]).then(() => undefined)
  await schemaPromise
  try { await database.execute('ALTER TABLE webhooks ADD COLUMN secret_ciphertext TEXT') } catch { /* already migrated */ }
  return database
}
