package com.iam.dir.common;

import java.security.SecureRandom;
import java.util.UUID;

/**
 * Generates RFC 9562 version 7 UUIDs: a 48-bit Unix millisecond timestamp followed by random bits,
 * so new ids sort by creation time and keep B-tree index inserts local.
 */
public final class UuidV7 {

	private static final SecureRandom RANDOM = new SecureRandom();

	private UuidV7() {
	}

	public static UUID generate() {
		return generate(System.currentTimeMillis());
	}

	static UUID generate(long epochMillis) {
		byte[] random = new byte[10];
		RANDOM.nextBytes(random);

		long msb = (epochMillis & 0xFFFF_FFFF_FFFFL) << 16; // 48-bit timestamp
		msb |= 0x7000L; // version 7
		msb |= ((random[0] & 0x0FL) << 8) | (random[1] & 0xFFL); // 12 random bits (rand_a)

		long lsb = 0;
		for (int i = 2; i < 10; i++) {
			lsb = (lsb << 8) | (random[i] & 0xFFL);
		}
		lsb = (lsb & 0x3FFF_FFFF_FFFF_FFFFL) | 0x8000_0000_0000_0000L; // IETF variant + 62 random bits

		return new UUID(msb, lsb);
	}

}
