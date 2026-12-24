package com.iam.dir.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class UuidV7Test {

	@Test
	void hasVersion7AndIetfVariant() {
		UUID id = UuidV7.generate();
		assertThat(id.version()).isEqualTo(7);
		assertThat(id.variant()).isEqualTo(2);
	}

	@Test
	void embedsTheTimestampSoIdsSortByTime() {
		long millis = 1_766_448_000_000L;
		UUID earlier = UuidV7.generate(millis);
		UUID later = UuidV7.generate(millis + 1);
		assertThat(earlier.getMostSignificantBits() >>> 16).isEqualTo(millis);
		assertThat(earlier.toString()).isLessThan(later.toString());
	}

	@Test
	void isUnique() {
		Set<UUID> ids = new HashSet<>();
		for (int i = 0; i < 10_000; i++) {
			ids.add(UuidV7.generate());
		}
		assertThat(ids).hasSize(10_000);
	}

}
