// Browser-only history. The API key, token and plaintext are never stored.
import type { Credentials } from "./store";
const utf8 = new TextEncoder();
export async function vault(c: Credentials, env: string) {
  const identity = utf8.encode(
    JSON.stringify(["argus-history-v1", location.origin, c.user, env]),
  );
  const seed = await crypto.subtle.importKey(
    "raw",
    utf8.encode(JSON.stringify([c.key, c.token])),
    "PBKDF2",
    false,
    ["deriveKey"],
  );
  const key = await crypto.subtle.deriveKey(
    { name: "PBKDF2", salt: identity, iterations: 600000, hash: "SHA-256" },
    seed,
    { name: "AES-GCM", length: 256 },
    false,
    ["encrypt", "decrypt"],
  );
  const slot =
    "argus.history." +
    Array.from(
      new Uint8Array(await crypto.subtle.digest("SHA-256", identity)),
      (x) => x.toString(16).padStart(2, "0"),
    ).join("");
  let serial = 0;
  return {
    async read() {
      const data = localStorage.getItem(slot);
      if (!data) return [];
      const bytes = Uint8Array.from(atob(data), (c) => c.charCodeAt(0));
      const plain = await crypto.subtle.decrypt(
        { name: "AES-GCM", iv: bytes.slice(0, 12) },
        key,
        bytes.slice(12),
      );
      return JSON.parse(new TextDecoder().decode(plain));
    },
    async save(json: string) {
      const ticket = ++serial;
      const iv = crypto.getRandomValues(new Uint8Array(12));
      const data = new Uint8Array(
        await crypto.subtle.encrypt(
          { name: "AES-GCM", iv },
          key,
          utf8.encode(json),
        ),
      );
      let binary = String.fromCharCode(...iv);
      for (let i = 0; i < data.length; i += 8192)
        binary += String.fromCharCode(...data.subarray(i, i + 8192));
      if (ticket === serial) localStorage.setItem(slot, btoa(binary));
    },
    clear() {
      serial++;
      localStorage.removeItem(slot);
    },
  };
}
