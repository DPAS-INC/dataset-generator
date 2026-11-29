package generator;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;
import java.lang.reflect.Constructor;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.google.common.collect.Table;
import com.google.common.collect.TreeBasedTable;

class PaperStateCodeTest {
      private static final List<String> PAPER_CLASSES = List.of(
                  "generator.StateCalculator", "generator.CalcStateDyn");

      @TempDir
      Path tempDirectory;

      @Test
      void paperImplementationCompilesAndRetainsTrimAndDrawCalculations() throws Exception {
            ClassLoader paperLoader = compilePaperImplementation();
            Class<?> stateCalculatorClass = paperLoader.loadClass("generator.StateCalculator");
            Class<?> dynamicCalculatorClass = paperLoader.loadClass("generator.CalcStateDyn");

            assertProcessConstants(stateCalculatorClass);
            assertProcessConstants(dynamicCalculatorClass);

            Table<Integer, Integer, String> data = TreeBasedTable.create();
            Table<Integer, Integer, String> state = TreeBasedTable.create();
            Map<String, Integer> dataColumns = addDataColumns(data);
            addStateColumns(state, data, dataColumns);

            Constructor<?> constructor = stateCalculatorClass.getConstructor(
                        Table.class, Table.class, int.class, int.class);
            Object calculator = constructor.newInstance(data, state, 3, dataColumns.size() + 1);
            stateCalculatorClass.getMethod("calcState").invoke(calculator);

            double machineSpeed = Double.parseDouble(data.get(3, dataColumns.get("MV_MachineSpeed")));
            assertEquals(110.0, machineSpeed, 0.000001,
                        "Paper Draw calculation must continue using DRAW_FACTOR=1.1");

            double expectedSliceOpening = 1000.0 * 12.0 / (7.48 * 95.0 * 20.0);
            double sliceOpening = Double.parseDouble(data.get(3, dataColumns.get("MV_SliceOpening")));
            assertEquals(expectedSliceOpening, sliceOpening, 0.000001,
                        "Paper Trim calculation must continue using TRIM_AMOUNT=20");
      }

      private ClassLoader compilePaperImplementation() throws Exception {
            Path sourceDirectory = Files.createDirectories(tempDirectory.resolve("src/generator"));
            Path classesDirectory = Files.createDirectories(tempDirectory.resolve("classes"));
            Path projectDirectory = Path.of("").toAbsolutePath();

            Path stateSource = sourceDirectory.resolve("StateCalculator.java");
            Path dynamicsSource = sourceDirectory.resolve("CalcStateDyn.java");
            Files.copy(projectDirectory.resolve("state_code/StateCalculator/StateCalculator_Paper.java"), stateSource);
            Files.copy(projectDirectory.resolve("state_code/CalcStateDyn/CalcStateDyn_Paper.java"), dynamicsSource);

            String executable = System.getProperty("os.name").toLowerCase().contains("win")
                        ? "javac.exe" : "javac";
            Path compiler = Path.of(System.getProperty("java.home"), "bin", executable);
            String compileClasspath = System.getProperty("java.class.path") + File.pathSeparator
                        + Path.of(Table.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Process process = new ProcessBuilder(
                        compiler.toString(), "--release", "17",
                        "-classpath", compileClasspath,
                        "-d", classesDirectory.toString(),
                        stateSource.toString(), dynamicsSource.toString())
                        .redirectErrorStream(true)
                        .start();
            String compilerOutput = new String(process.getInputStream().readAllBytes());
            int result = process.waitFor();
            assertEquals(0, result, "Paper-specific state code must compile:\n" + compilerOutput);

            return new PaperClassLoader(new URL[] { classesDirectory.toUri().toURL() },
                        PaperStateCodeTest.class.getClassLoader());
      }

      @SuppressWarnings("unchecked")
      private void assertProcessConstants(Class<?> implementationClass) throws Exception {
            Map<String, Double> processVariables = (Map<String, Double>) implementationClass
                        .getField("PROCESS_VARIABLES").get(null);
            assertEquals(20.0, processVariables.get("TRIM_AMOUNT"));
            assertEquals(1.1, processVariables.get("DRAW_FACTOR"));
      }

      private Map<String, Integer> addDataColumns(Table<Integer, Integer, String> data) {
            Map<String, String> inputs = new LinkedHashMap<>();
            inputs.put("MV_SWSpecificEnergy", "1");
            inputs.put("MV_HWSpecificEnergy", "1");
            inputs.put("MV_OCCSpecificEnergy", "1");
            inputs.put("MV_WireSpeed", "100");
            inputs.put("MV_JettoWire", "0.95");
            inputs.put("MV_ThinStockFlow", "1000");
            inputs.put("MV_SWFlow", "50");
            inputs.put("MV_HWFlow", "40");
            inputs.put("MV_OCCFlow", "30");
            inputs.put("PulpEye_SWCrill", "1");
            inputs.put("PulpEye_HWCrill", "2");
            inputs.put("PulpEye_OCCCrill", "3");

            Map<String, Integer> columns = new LinkedHashMap<>();
            int column = 2;
            for (Map.Entry<String, String> input : inputs.entrySet()) {
                  columns.put(input.getKey(), column);
                  data.put(1, column, input.getKey());
                  data.put(3, column, input.getValue());
                  column++;
            }
            return columns;
      }

      private void addStateColumns(Table<Integer, Integer, String> state,
                  Table<Integer, Integer, String> data, Map<String, Integer> dataColumns) {
            List<String> states = List.of(
                        "MV_SWFreeness", "MV_HWFreeness", "MV_OCCFreeness",
                        "MV_SWPct", "MV_HWPct", "MV_OCCPct",
                        "MV_HeadboxPressure", "MV_SliceOpening", "MV_MachineSpeed",
                        "QCS_BoneDryWeight", "QCS_BasisWeight", "QCS_Moisture", "QCS_Caliper",
                        "PulpEye_BlendFreeness", "PulpEye_BlendCrill");
            int column = dataColumns.size() + 2;
            for (String stateName : states) {
                  dataColumns.put(stateName, column);
                  data.put(1, column, stateName);
                  data.put(3, column, "0");
                  state.put(1, column, stateName);
                  state.put(6, column, "0");
                  column++;
            }
      }

      private static final class PaperClassLoader extends URLClassLoader {
            PaperClassLoader(URL[] urls, ClassLoader parent) {
                  super(urls, parent);
            }

            @Override
            protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                  synchronized (getClassLoadingLock(name)) {
                        if (PAPER_CLASSES.contains(name)) {
                              Class<?> loaded = findLoadedClass(name);
                              if (loaded == null) {
                                    loaded = findClass(name);
                              }
                              if (resolve) {
                                    resolveClass(loaded);
                              }
                              return loaded;
                        }
                        return super.loadClass(name, resolve);
                  }
            }
      }
}
