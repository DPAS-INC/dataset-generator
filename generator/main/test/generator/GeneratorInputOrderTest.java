package generator;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.google.common.collect.Table;
import com.google.common.collect.TreeBasedTable;

class GeneratorInputOrderTest {
      @TempDir
      Path outputDirectory;

      @Test
      void randomizerProducesEveryOrderExactlyOnceForDifferentInputCounts() {
            for (int inputCount : List.of(0, 1, 2, 8)) {
                  List<Integer> orders = Form.randomizedInputOrders(inputCount);
                  Set<Integer> expected = new HashSet<>();
                  for (int order = 1; order <= inputCount; order++) {
                        expected.add(order);
                  }

                  assertEquals(inputCount, orders.size());
                  assertEquals(expected, new HashSet<>(orders));
            }
      }

      @Test
      void isolatedMovesFollowConfiguredInputOrder() throws Exception {
            createGenerator(0.0, 1.0).createInputs();

            List<String> rows = Files.readAllLines(outputDirectory.resolve("data.csv"));
            String[] firstIsolatedMove = rows.get(6).split(",");
            // B has order 1, so its minimum move happens first while A remains at its average.
            assertEquals(5.0, Double.parseDouble(firstIsolatedMove[1]));
      }

      @Test
      void uncoupledMovesUseConfiguredOrderPositions() throws Exception {
            createGenerator(1.0, 0.0).createInputs();

            List<String> rows = Files.readAllLines(outputDirectory.resolve("data.csv"));
            String[] firstOrderPositionOfSecondMove = rows.get(5).split(",");
            // A is configured as order 2, so it stays at minimum during order position 1.
            assertEquals(0.0, Double.parseDouble(firstOrderPositionOfSecondMove[1]));
      }

      private Generator createGenerator(double uncoupledMoves, double isolatedMoves) {
            Table<Integer, Integer, String> output = TreeBasedTable.create();
            output.put(1, 2, "Output");
            output.put(2, 2, "Description");
            LinkedHashMap<String, Table<Integer, Integer, String>> labOutputs = new LinkedHashMap<>();
            Table<Integer, Integer, String> lab = TreeBasedTable.create();
            lab.put(1, 1, "Variable");
            lab.put(2, 1, "B");
            labOutputs.put("Lab", lab);

            HashMap<String, Double> process = new HashMap<>();
            process.put("Process", 60.0);
            process.put("QCS", 60.0);
            process.put("Lab", 60.0);
            process.put("Pulpeye", 60.0);
            process.put("Settle", 0.0);
            process.put("Uncoupled", uncoupledMoves);
            process.put("Isolated", isolatedMoves);
            process.put("LabOffset", 0.0);
            process.put("Coupled", 0.0);
            return new Generator(inputsWithReversedExecutionOrder(), output, labOutputs,
                        TreeBasedTable.create(), process, "", outputDirectory.toFile());
      }

      private Table<Integer, Integer, String> inputsWithReversedExecutionOrder() {
            Table<Integer, Integer, String> input = TreeBasedTable.create();
            String[] headers = { "Inputs", "Description", "Deadtime Reel", "Lag1 Reel", "Lag2 Reel",
                        "Noise", "MV Lag", "Max", "Min", "Sin Period", "Sin Amplitude", "Order" };
            for (int row = 1; row <= headers.length; row++) {
                  input.put(row, 1, headers[row - 1]);
            }
            addInput(input, 2, "A", "2");
            addInput(input, 3, "B", "1");
            return input;
      }

      private void addInput(Table<Integer, Integer, String> input, int column, String name, String order) {
            input.put(1, column, name);
            input.put(2, column, "Description");
            input.put(3, column, "0");
            input.put(4, column, "0");
            input.put(5, column, "0");
            input.put(6, column, "0");
            input.put(7, column, "0");
            input.put(8, column, "10");
            input.put(9, column, "0");
            input.put(10, column, "60");
            input.put(11, column, "0");
            input.put(12, column, order);
      }
}
