package generator;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.google.common.collect.Table;
import com.google.common.collect.TreeBasedTable;

class NoStateGenerationTest {
      @TempDir
      Path outputDirectory;

      @Test
      void noStateConfigurationLoadsAndGeneratesWithoutTrimOrDraw() throws Exception {
            Path configuration = Path.of("config", "NoState");
            Table<Integer, Integer, String> input = read(configuration.resolve("input.csv"));
            Table<Integer, Integer, String> output = read(configuration.resolve("output.csv"));
            Table<Integer, Integer, String> state = read(configuration.resolve("state.csv"));
            Table<Integer, Integer, String> processTable = read(configuration.resolve("process.csv"));
            ProcessConfiguration.Values loadedProcess = ProcessConfiguration.read(processTable);

            HashMap<String, Double> process = new HashMap<>();
            // Use short periods/move counts so the regression test exercises the complete
            // generation pipeline without creating the production-sized dataset.
            process.put("Process", loadedProcess.processPeriod());
            process.put("QCS", loadedProcess.processPeriod());
            process.put("Lab", loadedProcess.processPeriod() * 2);
            process.put("Pulpeye", loadedProcess.processPeriod());
            process.put("Settle", 0.0);
            process.put("Uncoupled", 1.0);
            process.put("Isolated", loadedProcess.isolatedMoves());
            process.put("LabOffset", loadedProcess.labOffset());
            process.put("Coupled", 0.0);

            LinkedHashMap<String, Table<Integer, Integer, String>> labs = noStateLabOutputs();
            Generator generator = new Generator(input, output, labs, state, process,
                        loadedProcess.startDate(), outputDirectory.toFile());

            generator.createInputs();
            generator.calcState();
            generator.calcStateDyn();
            generator.calcLab();
            generator.createDataset();

            assertFalse(Files.exists(outputDirectory.resolve("data.csv")),
                        "Temporary generation file should be removed after the final dataset is written");
            try (var generatedFiles = Files.list(outputDirectory)) {
                  assertTrue(generatedFiles.anyMatch(path -> !path.getFileName().toString().equals("data.csv")));
            }
            assertFalse(processTable.column(1).containsValue("Trim (ft)"));
            assertFalse(processTable.column(1).containsValue("Draw"));
      }

      private LinkedHashMap<String, Table<Integer, Integer, String>> noStateLabOutputs() {
            Table<Integer, Integer, String> lab = TreeBasedTable.create();
            lab.put(1, 2, "Weight");
            lab.put(1, 3, "Asymptote");
            lab.put(1, 4, "Order");
            lab.put(1, 5, "Slope");
            lab.put(1, 6, "Gainmodel");
            lab.put(1, 7, "Direction");
            lab.put(1, 8, "Gainshape");
            labRow(lab, 2, "MV_FillerFlow", "50", "", "2", "", "0", "0", "1");
            labRow(lab, 3, "MV_PressLoad", "50", "", "2", "", "0", "1", "0");

            LinkedHashMap<String, Table<Integer, Integer, String>> labs = new LinkedHashMap<>();
            labs.put("Lab_Tensile", lab);
            return labs;
      }

      private void labRow(Table<Integer, Integer, String> table, int row, String variable,
                  String weight, String asymptote, String order, String slope,
                  String gainModel, String direction, String gainShape) {
            table.put(row, 1, variable);
            table.put(row, 2, weight);
            table.put(row, 3, asymptote);
            table.put(row, 4, order);
            table.put(row, 5, slope);
            table.put(row, 6, gainModel);
            table.put(row, 7, direction);
            table.put(row, 8, gainShape);
      }

      private Table<Integer, Integer, String> read(Path path) throws IOException {
            Table<Integer, Integer, String> table = TreeBasedTable.create();
            ConfigurationCsv.read(path.toFile(), table);
            return table;
      }
}
