package generator;

import java.io.File;
import java.io.IOException;
import java.util.Map;

import com.google.common.collect.Table;
import com.google.common.collect.TreeBasedTable;

/** Writes the current configuration state without generating a dataset. */
final class ConfigurationSaver {
      private ConfigurationSaver() {
      }

      /** Finds the config folder beside the running application, independent of the launch directory. */
      static File applicationConfigDirectory() throws IOException {
            File codeLocation = null;
            try {
                  codeLocation = new File(ConfigurationSaver.class.getProtectionDomain().getCodeSource()
                              .getLocation().toURI());
            } catch (Exception e) {
                  // Some launchers do not expose a usable CodeSource URL. The
                  // classpath often still identifies the application JAR.
                  String classPath = System.getProperty("java.class.path", "");
                  if (!classPath.isBlank()) {
                        String firstEntry = classPath.split(java.util.regex.Pattern.quote(File.pathSeparator), 2)[0];
                        if (!firstEntry.isBlank()) {
                              codeLocation = new File(firstEntry);
                        }
                  }
            }
            return findApplicationConfigDirectory(codeLocation, new File("."));
      }

      static File findApplicationConfigDirectory(File codeLocation, File workingDirectory) throws IOException {
            File location = codeLocation == null ? null : codeLocation.getCanonicalFile();
            if (location != null && location.isFile()) {
                  location = location.getParentFile();
            }

            // Covers IDE output (bin), Maven output (target/classes), and packaged JARs
            // (target/dataset-generator.jar).
            for (int level = 0; location != null && level < 4; level++) {
                  File candidate = new File(location, "config");
                  if (candidate.isDirectory()) {
                        return candidate.getCanonicalFile();
                  }
                  location = location.getParentFile();
            }

            // Also search the launch directory and its parents. This handles JAR
            // launchers that do not expose their code location to the application.
            location = workingDirectory.getCanonicalFile();
            for (int level = 0; location != null && level < 4; level++) {
                  File candidate = new File(location, "config");
                  if (candidate.isDirectory()) {
                        return candidate.getCanonicalFile();
                  }
                  location = location.getParentFile();
            }

            // Covers launching the source project from the repository root.
            File repositoryConfig = new File(workingDirectory, "generator/main/config");
            if (repositoryConfig.isDirectory()) {
                  return repositoryConfig.getCanonicalFile();
            }

            return new File(workingDirectory, "config").getCanonicalFile();
      }

      /**
       * Creates a named configuration folder directly beneath the application's
       * config directory.
       */
      static File createConfigurationDirectory(File configDirectory, String configurationName) throws IOException {
            if (configurationName == null || configurationName.isBlank()) {
                  throw new IOException("Please enter a folder name");
            }

            File canonicalConfigDirectory = configDirectory.getCanonicalFile();
            if (!canonicalConfigDirectory.exists() && !canonicalConfigDirectory.mkdirs()) {
                  throw new IOException("Could not create the config folder");
            }
            if (!canonicalConfigDirectory.isDirectory()) {
                  throw new IOException("The config path is not a directory");
            }

            File configurationDirectory = new File(canonicalConfigDirectory, configurationName).getCanonicalFile();
            if (!canonicalConfigDirectory.equals(configurationDirectory.getParentFile())) {
                  throw new IOException("Configuration name must be a folder name, not a path");
            }
            if (configurationDirectory.exists()) {
                  throw new IOException("Folder already exists");
            }
            if (!configurationDirectory.mkdir()) {
                  throw new IOException("Could not create folder");
            }
            return configurationDirectory;
      }

      static void save(File directory, Table<Integer, Integer, String> input,
                  Table<Integer, Integer, String> state, Table<Integer, Integer, String> output,
                  Table<Integer, String, String> descriptions,
                  Map<String, Table<Integer, Integer, String>> labOutputs,
                  Map<String, Double> processVariables, String startDate)
                  throws IOException {
            if (directory == null || !directory.isDirectory()) {
                  throw new IOException("The save folder does not exist or is not a directory");
            }

            // Build and validate every derived table before creating any files, so an
            // invalid configuration cannot leave a partially saved folder behind.
            Table<Integer, Integer, String> processDescriptions = processDescriptions(descriptions);
            Table<Integer, Integer, String> process = processConfiguration(processVariables, startDate);
            Table<Integer, Integer, String> labs = labConfiguration(labOutputs);

            write(directory, input, "input");
            write(directory, state, "state");
            write(directory, output, "output");
            write(directory, processDescriptions, "processDesc");
            write(directory, process, "process");
            write(directory, labs, "labOutputs");
      }

      private static void write(File directory, Table<Integer, Integer, String> table, String name)
                  throws IOException {
            ConfigurationCsv.write(new File(directory, name + ".csv"), table);
      }

      static Table<Integer, Integer, String> processDescriptions(
                  Table<Integer, String, String> descriptions) {
            Table<Integer, Integer, String> result = TreeBasedTable.create();
            result.put(1, 1, "Description");
            result.put(2, 1, "Deadtime Reel (min)");
            result.put(3, 1, "Lag 1 Reel (min)");
            result.put(4, 1, "Lag 2 Reel (min)");
            for (int column = 1; column <= descriptions.rowKeySet().size(); column++) {
                  result.put(1, column + 1, descriptions.get(column, "Name"));
                  result.put(2, column + 1, descriptions.get(column, "Deadtime Reel"));
                  result.put(3, column + 1, descriptions.get(column, "Lag 1"));
                  result.put(4, column + 1, descriptions.get(column, "Lag 2"));
            }
            return result;
      }

      static Table<Integer, Integer, String> processConfiguration(Map<String, Double> variables,
                  String startDate) throws IOException {
            String[] headers = { "Start Date", "Process Period (sec)", "Analyzer 1 Period", "Lab Period (sec)",
                        "Analyzer 2 Period", "Added Settle Time (sec)", "Uncoupled Moves", "Isolated Moves",
                        "Lab Offset (sec)" };
            String[] keys = { null, "Process", "QCS", "Lab", "Pulpeye", "Settle", "Uncoupled", "Isolated",
                        "LabOffset" };

            Table<Integer, Integer, String> result = TreeBasedTable.create();
            for (int row = 1; row <= headers.length; row++) {
                  result.put(row, 1, headers[row - 1]);
                  String key = keys[row - 1];
                  if (key == null) {
                        result.put(row, 2, startDate == null ? "" : startDate);
                  } else {
                        Double value = variables.get(key);
                        if (value == null) {
                              throw new IOException("Missing process setting: " + key);
                        }
                        result.put(row, 2, value.toString());
                  }
            }
            return result;
      }

      static Table<Integer, Integer, String> labConfiguration(
                  Map<String, Table<Integer, Integer, String>> labOutputs) {
            Table<Integer, Integer, String> result = TreeBasedTable.create();
            int row = 1;
            for (Map.Entry<String, Table<Integer, Integer, String>> entry : labOutputs.entrySet()) {
                  result.put(row, 1, entry.getKey());
                  for (int column = 2; column <= 8; column++) {
                        result.put(row, column, "");
                  }

                  Table<Integer, Integer, String> table = entry.getValue();
                  for (int sourceRow = 2; sourceRow <= table.rowKeySet().size(); sourceRow++) {
                        row++;
                        for (int column = 1; column <= 8; column++) {
                              String value = table.get(sourceRow, column);
                              result.put(row, column, value == null ? "" : value);
                        }
                  }

                  row++;
                  for (int column = 1; column <= 8; column++) {
                        result.put(row, column, "");
                  }
                  row++;
            }
            return result;
      }
}
