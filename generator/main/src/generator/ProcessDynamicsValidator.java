package generator;

/**
 * Calculates and validates the duration represented by process-area dynamics.
 */
final class ProcessDynamicsValidator {
      private static final double SECONDS_PER_MINUTE = 60.0;

      private ProcessDynamicsValidator() {
      }

      static double cumulativeDurationSeconds(double deadtimeMinutes, double lag1Minutes, double lag2Minutes) {
            return (deadtimeMinutes + lag1Minutes + lag2Minutes) * SECONDS_PER_MINUTE;
      }

      static boolean isShorterThanProcessPeriod(double deadtimeMinutes, double lag1Minutes, double lag2Minutes,
                  double processPeriodSeconds) {
            return cumulativeDurationSeconds(deadtimeMinutes, lag1Minutes, lag2Minutes) < processPeriodSeconds;
      }
}
