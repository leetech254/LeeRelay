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
  schemaPromise ??= (async () => {
    await database.batch([
      `CREATE TABLE IF NOT EXISTS accounts (id TEXT PRIMARY KEY, name TEXT NOT NULL, email TEXT NOT NULL UNIQUE, password_hash TEXT NOT NULL, created_at TEXT NOT NULL)`,
      `CREATE TABLE IF NOT EXISTS sessions (token_hash TEXT PRIMARY KEY, account_id TEXT NOT NULL, expires_at TEXT NOT NULL, created_at TEXT NOT NULL, FOREIGN KEY (account_id) REFERENCES accounts(id) ON DELETE CASCADE)`,
      `CREATE TABLE IF NOT EXISTS api_keys (id TEXT PRIMARY KEY, account_id TEXT NOT NULL, key_prefix TEXT NOT NULL, key_hash TEXT NOT NULL UNIQUE, label TEXT NOT NULL, created_at TEXT NOT NULL, revoked_at TEXT, FOREIGN KEY (account_id) REFERENCES accounts(id) ON DELETE CASCADE)`,
      `CREATE TABLE IF NOT EXISTS webhooks (id TEXT PRIMARY KEY, account_id TEXT NOT NULL, url TEXT NOT NULL, secret_hash TEXT NOT NULL, secret_ciphertext TEXT, events TEXT NOT NULL, active INTEGER NOT NULL DEFAULT 1, created_at TEXT NOT NULL, updated_at TEXT NOT NULL, FOREIGN KEY (account_id) REFERENCES accounts(id) ON DELETE CASCADE)`,
      `CREATE TABLE IF NOT EXISTS devices (id TEXT PRIMARY KEY, account_id TEXT NOT NULL, name TEXT NOT NULL, phone_number TEXT, selected_sim TEXT, status TEXT NOT NULL DEFAULT 'PENDING', last_seen TEXT, created_at TEXT NOT NULL, FOREIGN KEY (account_id) REFERENCES accounts(id) ON DELETE CASCADE)`,
      `CREATE TABLE IF NOT EXISTS messages (id TEXT PRIMARY KEY, account_id TEXT NOT NULL, batch_id TEXT NOT NULL, recipient TEXT NOT NULL, body TEXT NOT NULL, status TEXT NOT NULL DEFAULT 'QUEUED', device_id TEXT, requested_at TEXT NOT NULL, sent_at TEXT, delivered_at TEXT, error_message TEXT, FOREIGN KEY (account_id) REFERENCES accounts(id) ON DELETE CASCADE)`,
      `CREATE INDEX IF NOT EXISTS sessions_account_idx ON sessions(account_id)`,
      `CREATE INDEX IF NOT EXISTS api_keys_account_idx ON api_keys(account_id)`,
      `CREATE INDEX IF NOT EXISTS webhooks_account_idx ON webhooks(account_id)`,
      `CREATE INDEX IF NOT EXISTS devices_account_idx ON devices(account_id)`,
      `CREATE INDEX IF NOT EXISTS messages_account_idx ON messages(account_id, requested_at DESC)`,
    ])
    try {
      await database.execute('ALTER TABLE webhooks ADD COLUMN secret_ciphertext TEXT')
    } catch (error) {
      if (!String(error).toLowerCase().includes('duplicate column') && !String(error).toLowerCase().includes('already exists')) throw error
    }
  })()
  await schemaPromise
  return database
}
