package generator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ProcessDynamicsValidatorTest {
      @Test
      void calculatesCumulativeDynamicsInSeconds() {
            assertEquals(120.0, ProcessDynamicsValidator.cumulativeDurationSeconds(0.5, 1.0, 0.5));
      }

      @Test
      void detectsDynamicsShorterThanProcessPeriod() {
            assertTrue(ProcessDynamicsValidator.isShorterThanProcessPeriod(0.1, 0.1, 0.1, 20.0));
      }

      @Test
      void acceptsDynamicsEqualToProcessPeriod() {
            assertFalse(ProcessDynamicsValidator.isShorterThanProcessPeriod(0.1, 0.1, 0.1, 18.0));
      }

      @Test
      void acceptsDynamicsLongerThanProcessPeriod() {
            assertFalse(ProcessDynamicsValidator.isShorterThanProcessPeriod(0.5, 1.0, 0.5, 5.0));
      }
}
