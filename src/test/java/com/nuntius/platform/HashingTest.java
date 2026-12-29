package com.nuntius.platform;


import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class HashingTest {

    @Test
    void producesTheKnownSha256OfAbc() {
        assertThat(Hashing.sha256Hex("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    void outputIsSixtyFourLowerCaseHexCharacters() {
        assertThat(Hashing.sha256Hex("anything")).matches("[0-9a-f]{64}");
    }
}