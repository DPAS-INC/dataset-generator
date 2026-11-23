package generator;

import java.io.IOException;
import java.util.Locale;

import com.google.common.collect.Table;

/**
 * Reads the generic process settings by header name.
 *
 * <p>This keeps configuration loading independent of row order and ignores
 * application-specific legacy rows such as Trim and Draw. Isolated Moves and
 * Lab Offset default to zero so configurations created before those generic
 * fields were introduced remain loadable.</p>
 */
final class ProcessConfiguration {
      record Values(String startDate, double processPeriod, double analyzer1Period,
                  double labPeriod, double analyzer2Period, double settleTime,
                  double uncoupledMoves, double isolatedMoves, double labOffset) {
      }

      private ProcessConfiguration() {
      }

      static Values read(Table<Integer, Integer, String> table) throws IOException {
            return new Values(
                        requiredText(table, "Start Date"),
                        requiredNumber(table, "Process Period (sec)"),
                        requiredNumber(table, "Analyzer 1 Period", "QCS Period (sec)"),
                        requiredNumber(table, "Lab Period (sec)"),
                        requiredNumber(table, "Analyzer 2 Period", "PulpEye Period (sec)"),
                        requiredNumber(table, "Added Settle Time (sec)"),
                        requiredNumber(table, "Uncoupled Moves"),
                        optionalNumber(table, 0.0, "Isolated Moves"),
                        optionalNumber(table, 0.0, "Lab Offset (sec)"));
      }

      private static String requiredText(Table<Integer, Integer, String> table, String... headers)
                  throws IOException {
            String value = find(table, headers);
            if (value == null || value.isBlank()) {
                  throw new IOException("Missing process setting: " + headers[0]);
            }
            return value.trim();
      }

      private static double requiredNumber(Table<Integer, Integer, String> table, String... headers)
                  throws IOException {
            String value = requiredText(table, headers);
            return parseNumber(headers[0], value);
      }

      private static double optionalNumber(Table<Integer, Integer, String> table, double defaultValue,
                  String... headers) throws IOException {
            String value = find(table, headers);
            if (value == null || value.isBlank()) {
                  return defaultValue;
            }
            return parseNumber(headers[0], value.trim());
      }

      private static double parseNumber(String header, String value) throws IOException {
            try {
                  return Double.parseDouble(value);
            } catch (NumberFormatException e) {
                  throw new IOException("Process setting must be numeric: " + header, e);
            }
      }

      private static String find(Table<Integer, Integer, String> table, String... headers) {
            for (Integer row : table.rowKeySet()) {
                  String actualHeader = table.get(row, 1);
                  if (actualHeader == null) {
                        continue;
                  }
                  String normalizedActual = normalize(actualHeader);
                  for (String header : headers) {
                        if (normalizedActual.equals(normalize(header))) {
                              return table.get(row, 2);
                        }
                  }
            }
            return null;
      }

      private static String normalize(String value) {
            return value.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
      }
}
