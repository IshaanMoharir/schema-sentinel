package com.ishaan.schemasentinel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class DependencyGraph {

    public record Edge(
            String fromObject,
            String toObject,
            String relationType
    ) {}

    private final Map<String, List<Edge>> dependentsByTarget = new HashMap<>();
    private final List<Edge> edges = new ArrayList<>();

    public void addEdge(String fromObject, String toObject, String relationType) {
        Edge edge = new Edge(fromObject, toObject, relationType);
        edges.add(edge);
        dependentsByTarget.computeIfAbsent(toObject, k -> new ArrayList<>()).add(edge);
    }

    public List<Edge> getDependentsOf(String targetObject) {
        return Collections.unmodifiableList(
                dependentsByTarget.getOrDefault(targetObject, List.of())
        );
    }

    public Set<String> getTransitiveDependentsOf(String targetObject) {
        Set<String> visited = new HashSet<>();
        dfs(targetObject, visited);
        visited.remove(targetObject);
        return visited;
    }

    private void dfs(String current, Set<String> visited) {
        for (Edge edge : dependentsByTarget.getOrDefault(current, List.of())) {
            if (visited.add(edge.fromObject())) {
                dfs(edge.fromObject(), visited);
            }
        }
    }

    public List<Edge> getEdges() {
        return Collections.unmodifiableList(edges);
    }
}