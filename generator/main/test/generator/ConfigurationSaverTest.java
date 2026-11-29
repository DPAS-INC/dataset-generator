package generator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.google.common.collect.Table;
import com.google.common.collect.TreeBasedTable;

class ConfigurationSaverTest {
      @TempDir
      Path tempDirectory;

      @Test
      void savesCurrentSettingsWithoutGeneratingDataset() throws IOException {
            Table<Integer, Integer, String> input = table("Inputs", "Current input");
            Table<Integer, Integer, String> state = table("State", "Current state");
            Table<Integer, Integer, String> output = table("Outputs", "Current output");
            Table<Integer, String, String> descriptions = TreeBasedTable.create();
            descriptions.put(1, "Name", "Current area");
            descriptions.put(1, "Deadtime Reel", "1");
            descriptions.put(1, "Lag 1", "2");
            descriptions.put(1, "Lag 2", "3");

            Table<Integer, Integer, String> lab = TreeBasedTable.create();
            lab.put(1, 2, "Weight");
            lab.put(2, 1, "Current input");
            lab.put(2, 2, "5");
            Map<String, Table<Integer, Integer, String>> labs = new LinkedHashMap<>();
            labs.put("Current output", lab);

            Map<String, Double> process = processSettings();
            process.put("Process", 15.0);

            ConfigurationSaver.save(tempDirectory.toFile(), input, state, output, descriptions, labs, process,
                        "10/29/26");

            Table<Integer, Integer, String> savedProcess = read("process.csv");
            ProcessConfiguration.Values reloadedProcess = ProcessConfiguration.read(savedProcess);
            assertEquals("15.0", savedProcess.get(2, 2));
            assertEquals(9, savedProcess.rowKeySet().size());
            assertFalse(savedProcess.column(1).containsValue("Trim (ft)"));
            assertFalse(savedProcess.column(1).containsValue("Draw"));
            assertEquals("10/29/26", reloadedProcess.startDate());
            assertEquals(15.0, reloadedProcess.processPeriod());
            assertEquals(60.0, reloadedProcess.analyzer1Period());
            assertEquals(1200.0, reloadedProcess.labPeriod());
            assertEquals(300.0, reloadedProcess.analyzer2Period());
            assertEquals(10000.0, reloadedProcess.settleTime());
            assertEquals(10.0, reloadedProcess.uncoupledMoves());
            assertEquals(0.0, reloadedProcess.isolatedMoves());
            assertEquals(0.0, reloadedProcess.labOffset());
            assertEquals("Current input", read("input.csv").get(1, 2));
            assertEquals("Current area", read("processDesc.csv").get(1, 2));
            assertEquals("Current output", read("labOutputs.csv").get(1, 1));
            assertFalse(Files.exists(tempDirectory.resolve("data")),
                        "Saving configuration must not generate a dataset");
      }

      @Test
      void reportsMissingSettingsWithoutWritingPartialConfiguration() {
            Map<String, Double> incompleteProcess = processSettings();
            incompleteProcess.remove("LabOffset");

            IOException error = assertThrows(IOException.class,
                        () -> ConfigurationSaver.save(tempDirectory.toFile(), table("Inputs", "Input"),
                                    table("State", "State"), table("Outputs", "Output"),
                                    TreeBasedTable.create(), new LinkedHashMap<>(), incompleteProcess,
                                    "10/29/26"));

            assertTrue(error.getMessage().contains("LabOffset"));
            assertFalse(Files.exists(tempDirectory.resolve("input.csv")));
      }

      @Test
      void createsNamedConfigurationDirectlyUnderConfigFolder() throws IOException {
            Path configDirectory = tempDirectory.resolve("config");

            File savedDirectory = ConfigurationSaver.createConfigurationDirectory(
                        configDirectory.toFile(), "Line 1 Setup");

            assertEquals(configDirectory.resolve("Line 1 Setup").toFile().getCanonicalFile(), savedDirectory);
            assertTrue(savedDirectory.isDirectory());
      }

      @Test
      void rejectsConfigurationNamesThatEscapeConfigFolder() {
            Path configDirectory = tempDirectory.resolve("config");

            assertThrows(IOException.class, () -> ConfigurationSaver.createConfigurationDirectory(
                        configDirectory.toFile(), ".." + File.separator + "outside"));
            assertFalse(Files.exists(tempDirectory.resolve("outside")));
      }

      @Test
      void savesAndReloadsSeveralNamedConfigurationsFromConfigFolder() throws IOException {
            Path configDirectory = tempDirectory.resolve("config");

            for (String configurationName : List.of("Day Shift", "Night Shift")) {
                  File savedDirectory = ConfigurationSaver.createConfigurationDirectory(
                              configDirectory.toFile(), configurationName);
                  ConfigurationSaver.save(savedDirectory, table("Inputs", configurationName),
                              table("State", "State"), table("Outputs", "Output"),
                              TreeBasedTable.create(), new LinkedHashMap<>(), processSettings(),
                              "10/29/26");

                  Table<Integer, Integer, String> loadedInput = TreeBasedTable.create();
                  ConfigurationCsv.read(configDirectory.resolve(configurationName).resolve("input.csv").toFile(),
                              loadedInput);
                  assertEquals(configurationName, loadedInput.get(1, 2));
            }
      }

      @Test
      void locatesApplicationConfigWhenLaunchedFromRepositoryRoot() throws IOException {
            Path applicationDirectory = Files.createDirectories(tempDirectory.resolve("generator/main"));
            Path applicationConfig = Files.createDirectory(applicationDirectory.resolve("config"));
            Path compiledClasses = Files.createDirectory(applicationDirectory.resolve("bin"));
            Files.createDirectory(tempDirectory.resolve("config"));

            File locatedConfig = ConfigurationSaver.findApplicationConfigDirectory(
                        compiledClasses.toFile(), tempDirectory.toFile());

            assertEquals(applicationConfig.toFile().getCanonicalFile(), locatedConfig);
      }

      private Table<Integer, Integer, String> table(String header, String currentValue) {
            Table<Integer, Integer, String> table = TreeBasedTable.create();
            table.put(1, 1, header);
            table.put(1, 2, currentValue);
            return table;
      }

      private Map<String, Double> processSettings() {
            Map<String, Double> process = new HashMap<>();
            process.put("Process", 5.0);
            process.put("QCS", 60.0);
            process.put("Lab", 1200.0);
            process.put("Pulpeye", 300.0);
            process.put("Settle", 10000.0);
            process.put("Uncoupled", 10.0);
            process.put("Isolated", 0.0);
            process.put("LabOffset", 0.0);
            return process;
      }

      private Table<Integer, Integer, String> read(String fileName) throws IOException {
            Table<Integer, Integer, String> table = TreeBasedTable.create();
            ConfigurationCsv.read(tempDirectory.resolve(fileName).toFile(), table);
            return table;
      }
}
