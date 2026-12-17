import * as Crypto from 'expo-crypto';

/**
 * Új kérésazonosító egy foglalási kísérlethez. Ugyanaz a kísérlet (pl. hálózati hiba utáni újrapróbálás, dupla
 * érintés) ugyanazt a kulcsot küldi, így a szerver legfeljebb egy foglalást hoz létre.
 */
export function newIdempotencyKey(): string {
  return Crypto.randomUUID();
}
