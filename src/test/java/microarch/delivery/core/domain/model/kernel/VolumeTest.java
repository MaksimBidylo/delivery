package microarch.delivery.core.domain.model.kernel;

import libs.errs.GeneralErrors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VolumeTest {

    @ParameterizedTest
    @ValueSource(ints = {0, 1, Integer.MAX_VALUE})
    void createsNonNegativeVolume(int value) {
        var result = Volume.create(value);

        assertTrue(result.isSuccess());
        assertEquals(value, result.getValue().getValue());
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, Integer.MIN_VALUE})
    void rejectsNegativeVolume(int value) {
        assertTrue(Volume.create(value).isFailure());
    }

    @ParameterizedTest
    @CsvSource({"0, 1, 1", "0, 2147483647, 2147483647", "5, 1, 6"})
    void increasesWithoutChangingOriginalVolume(int initialValue, int increase, int expectedValue) {
        var volume = Volume.create(initialValue).getValueOrThrow();

        var increased = volume.increase(increase).getValueOrThrow();

        assertEquals(expectedValue, increased.getValue());
        assertEquals(initialValue, volume.getValue());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void rejectsNonPositiveIncrease(int value) {
        var volume = Volume.create(5).getValueOrThrow();

        var result = volume.increase(value);

        assertTrue(result.isFailure());
        assertEquals(GeneralErrors.valueMustBeGreaterThan("value", value, 0), result.getError());
    }

    @ParameterizedTest
    @CsvSource({"5, 1, 4", "5, 4, 1", "5, 5, 0", "2147483647, 2147483646, 1", "2147483647, 2147483647, 0"})
    void decreasesWithoutChangingOriginalVolume(int initialValue, int decrease, int expectedValue) {
        var volume = Volume.create(initialValue).getValueOrThrow();

        var decreased = volume.decrease(decrease).getValueOrThrow();

        assertEquals(expectedValue, decreased.getValue());
        assertEquals(initialValue, volume.getValue());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void rejectsNonPositiveDecrease(int value) {
        var volume = Volume.create(5).getValueOrThrow();

        var result = volume.decrease(value);

        assertTrue(result.isFailure());
        assertEquals(GeneralErrors.valueMustBeGreaterThan("volume", value, 0), result.getError());
        assertEquals(5, volume.getValue());
    }

    @ParameterizedTest
    @CsvSource({"0, 1", "5, 6", "5, 2147483647"})
    void rejectsDecreaseBelowZero(int initialValue, int value) {
        var volume = Volume.create(initialValue).getValueOrThrow();

        var result = volume.decrease(value);

        assertTrue(result.isFailure());
        assertEquals(GeneralErrors.valueMustBeLessOrEqual("value", value, initialValue), result.getError());
        assertEquals(initialValue, volume.getValue());
    }

    @ParameterizedTest
    @CsvSource({
            "0, 0, 0, true",
            "5, 14, 20, true",
            "5, 15, 20, true",
            "5, 16, 20, false",
            "20, 1, 20, false",
            "21, 0, 20, false",
            "0, 2147483647, 2147483647, true",
            "1, 2147483647, 2147483647, false",
            "2147483647, 0, 2147483647, true",
            "2147483647, 2147483647, 2147483647, false"
    })
    void checksWhetherSumFitsWithinLimit(int initialValue, int otherValue, int limitValue, boolean expected) {
        var volume = Volume.create(initialValue).getValueOrThrow();
        var other = Volume.create(otherValue).getValueOrThrow();
        var limit = Volume.create(limitValue).getValueOrThrow();

        var result = volume.sumFitsWithin(other, limit);

        assertEquals(expected, result);
    }

    @Test
    void rejectsMissingVolumesWhenCheckingSum() {
        var volume = Volume.create(1).getValueOrThrow();

        assertFalse(volume.sumFitsWithin(null, volume));
        assertFalse(volume.sumFitsWithin(volume, null));
    }

    @Test
    void comparesVolumesByValue() {
        var volume = Volume.create(1).getValueOrThrow();
        var sameVolume = Volume.create(1).getValueOrThrow();
        var largerVolume = Volume.create(Integer.MAX_VALUE).getValueOrThrow();

        assertEquals(volume, sameVolume);
        assertEquals(volume.hashCode(), sameVolume.hashCode());
        assertNotEquals(volume, largerVolume);
    }
}
