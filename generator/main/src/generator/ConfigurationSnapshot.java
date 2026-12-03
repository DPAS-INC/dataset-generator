package generator;

import java.util.Map;
import java.util.List;

import com.google.common.collect.Table;

public record ConfigurationSnapshot(
    Map<String, Double> processVariables,
    String startDate,
    Table<Integer, String, String> desc,
    Table<Integer, Integer, String> input,
    Table<Integer, Integer, String> state,
    Table<Integer, Integer, String> output,
    Map<String, Table<Integer, Integer, String>> labOutputs,
    List<String> loadedStateVariables
) {}