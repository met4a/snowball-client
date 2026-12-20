import { DownloadBatchError, DownloadError } from '../download/DownloadManager.js';

/**
 * Why a mod could not be found, installed or updated, when the reason is the network or Modrinth
 * rather than the mod: in plain words, instead of "fetch failed" or "HTTP 503 for https://...".
 * Null when the error is not one of those (it already says what is wrong, such as "has no Fabric
 * version for Minecraft 26.2").
 */
export function explainModError(err: unknown): string | null {
  if (!(err instanceof Error)) return null;
  if (err.name === 'ModInstallError' || err.name === 'ProtectedModError') return null;
  const text = describe(err);
  if (/checksum mismatch|size mismatch/i.test(text)) {
    return "The download was damaged on the way: it didn't match the file Modrinth published, so nothing was installed. Try again.";
  }
  if (/\bHTTP 429\b/.test(text)) return 'Modrinth is getting too many requests right now. Wait a minute, then try again.';
  const server = /\bHTTP (5\d\d)\b/.exec(text);
  if (server) return `Modrinth isn't answering properly right now (error ${server[1]}). Try again later.`;
  if (/fetch failed|ENOTFOUND|EAI_AGAIN|ECONNREFUSED|ECONNRESET|ETIMEDOUT|ENETUNREACH|due to timeout|socket hang up/i.test(text)) {
    return "Can't reach Modrinth. Check your internet connection, then try again.";
  }
  return null;
}

/** The error's own message with its causes' messages and codes, and every failure of a batch. */
function describe(err: Error): string {
  const parts: string[] = [];
  const add = (e: unknown, depth: number) => {
    if (!e || depth > 4) return;
    const x = e as { message?: unknown; code?: unknown; cause?: unknown; causeError?: unknown; failures?: unknown };
    parts.push(String(x.message ?? e), String(x.code ?? ''));
    if (e instanceof DownloadBatchError) for (const f of e.failures) add(f, depth + 1);
    add(e instanceof DownloadError ? e.causeError : x.cause, depth + 1);
  };
  add(err, 0);
  return parts.join(' ');
}
