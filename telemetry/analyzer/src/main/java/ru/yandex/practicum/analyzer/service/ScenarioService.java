package ru.yandex.practicum.analyzer.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.analyzer.model.Action;
import ru.yandex.practicum.analyzer.model.Scenario;
import ru.yandex.practicum.analyzer.repository.ScenarioActionRepository;
import ru.yandex.practicum.analyzer.repository.ScenarioConditionRepository;
import ru.yandex.practicum.analyzer.repository.ScenarioRepository;
import ru.yandex.practicum.kafka.telemetry.event.SensorsSnapshotAvro;

import java.util.ArrayList;
import java.util.List;

import static java.util.stream.Collectors.groupingBy;

@Service
@RequiredArgsConstructor
public class ScenarioService {
    private final ScenarioRepository scenarios;
    private final ScenarioConditionRepository conditions;
    private final ScenarioActionRepository actions;
    private final ConditionEvaluator evaluator;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<Command> evaluate(SensorsSnapshotAvro snapshot) {
        var candidates = scenarios.findByHubIdOrderById(snapshot.getHubId());
        if (candidates.isEmpty()) {
            return List.of();
        }
        var ids = candidates.stream().map(Scenario::getId).toList();
        var rules = conditions.findBindings(ids).stream()
                .collect(groupingBy(ScenarioConditionRepository.Binding::getScenarioId));
        var commands = actions.findBindings(ids).stream()
                .collect(groupingBy(ScenarioActionRepository.Binding::getScenarioId));
        var result = new ArrayList<Command>();
        for (var scenario : candidates) {
            var checks = rules.getOrDefault(scenario.getId(), List.of());
            if (!checks.isEmpty() && checks.stream().allMatch(c ->
                    evaluator.matches(c.getCondition(), snapshot.getSensorsState().get(c.getSensorId())))) {
                for (var binding : commands.getOrDefault(scenario.getId(), List.of())) {
                    result.add(new Command(snapshot.getHubId(), scenario.getName(),
                            binding.getSensorId(), binding.getAction()));
                }
            }
        }
        return result;
    }

    public record Command(String hubId, String scenario, String sensorId, Action action) {
    }
}
