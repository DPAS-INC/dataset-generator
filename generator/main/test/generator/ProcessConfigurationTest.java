package generator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.google.common.collect.Table;
import com.google.common.collect.TreeBasedTable;

class ProcessConfigurationTest {
      @Test
      void readsEveryRepositoryConfigurationWithoutTrimOrDraw() throws IOException {
            try (Stream<Path> directories = Files.list(Path.of("config"))) {
                  for (Path directory : directories.filter(Files::isDirectory).toList()) {
                        Path processFile = directory.resolve("process.csv");
                        if (!Files.exists(processFile)) {
                              continue;
                        }

                        Table<Integer, Integer, String> table = read(processFile);
                        ProcessConfiguration.Values values = ProcessConfiguration.read(table);
                        
                        // NoState explicitly requires 20 isolated moves.
                        double expectedIsolatedMoves = directory.getFileName().toString().equals("NoState") ? 20.0 : 0.0;

                        assertEquals(5.0, values.processPeriod(), directory.toString());
                        assertEquals(expectedIsolatedMoves, values.isolatedMoves(), directory.toString());
                        assertEquals(0.0, values.labOffset(), directory.toString());
                        assertFalse(table.column(1).containsValue("Trim (ft)"), directory.toString());
                        assertFalse(table.column(1).containsValue("Draw"), directory.toString());
                  }
            }
      }

      @Test
      void loadsLegacyNoStateFileAndIgnoresApplicationSpecificRows() throws IOException {
            Table<Integer, Integer, String> table = TreeBasedTable.create();
            row(table, 1, "Start Date", "01/01/21");
            row(table, 2, "Process Period (sec)", "5.0");
            row(table, 3, "QCS Period (sec)", "60.0");
            row(table, 4, "Lab Period (sec)", "1200.0");
            row(table, 5, "PulpEye Period (sec)", "300.0");
            row(table, 6, "Added Settle Time (sec)", "10000.0");
            row(table, 7, "Uncoupled Moves", "10.0");
            row(table, 8, "Trim (ft)", "20.0");
            row(table, 9, "Draw", "1.1");

            ProcessConfiguration.Values values = ProcessConfiguration.read(table);

            assertEquals(0.0, values.isolatedMoves());
            assertEquals(0.0, values.labOffset());
      }

      @Test
      void readsStandardFieldsByNameRegardlessOfRowOrder() throws IOException {
            Table<Integer, Integer, String> table = TreeBasedTable.create();
            row(table, 1, "Lab Offset (sec)", "3");
            row(table, 2, "Uncoupled Moves", "10");
            row(table, 3, "Analyzer 2 Period", "300");
            row(table, 4, "Start Date", "10/29/26");
            row(table, 5, "Added Settle Time (sec)", "100");
            row(table, 6, "Lab Period (sec)", "1200");
            row(table, 7, "Isolated Moves", "2");
            row(table, 8, "Process Period (sec)", "5");
            row(table, 9, "Analyzer 1 Period", "60");

            ProcessConfiguration.Values values = ProcessConfiguration.read(table);

            assertEquals(2.0, values.isolatedMoves());
            assertEquals(3.0, values.labOffset());
      }

      @Test
      void rejectsMissingRequiredGenericSetting() {
            Table<Integer, Integer, String> table = TreeBasedTable.create();
            row(table, 1, "Start Date", "01/01/21");

            assertThrows(IOException.class, () -> ProcessConfiguration.read(table));
      }

      private Table<Integer, Integer, String> read(Path path) throws IOException {
            Table<Integer, Integer, String> table = TreeBasedTable.create();
            ConfigurationCsv.read(path.toFile(), table);
            return table;
      }

      private void row(Table<Integer, Integer, String> table, int row, String header, String value) {
            table.put(row, 1, header);
            table.put(row, 2, value);
      }
}
