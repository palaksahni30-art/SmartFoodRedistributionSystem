package com.smartfood.datastructures;

import java.util.*;

public class LocationGraph {

    public static class Edge {
        public String to;
        public double distance;

        public Edge(String to, double distance) {
            this.to = to;
            this.distance = distance;
        }
    }

    public static class PathResult {
        public double distance;
        public List<String> path;

        public PathResult(double distance, List<String> path) {
            this.distance = distance;
            this.path = path != null ? path : new ArrayList<>();
        }
    }

    public static class GraphEdge implements Comparable<GraphEdge> {
        public String from;
        public String to;
        public double distance;

        public GraphEdge(String from, String to, double distance) {
            this.from = from;
            this.to = to;
            this.distance = distance;
        }

        @Override
        public int compareTo(GraphEdge other) {
            int c = this.from.compareTo(other.from);
            if (c != 0) return c;
            return this.to.compareTo(other.to);
        }
    }

    private final Map<String, List<Edge>> adjList;

    public LocationGraph() {
        this.adjList = new HashMap<>();
    }

    public synchronized void clear() {
        adjList.clear();
    }

    public synchronized void addEdge(String from, String to, double distance) {
        adjList.computeIfAbsent(from, k -> new ArrayList<>()).add(new Edge(to, distance));
        adjList.computeIfAbsent(to, k -> new ArrayList<>()).add(new Edge(from, distance));
    }

    private static class NodeDistance implements Comparable<NodeDistance> {
        final double distance;
        final String location;

        NodeDistance(double distance, String location) {
            this.distance = distance;
            this.location = location;
        }

        @Override
        public int compareTo(NodeDistance o) {
            return Double.compare(this.distance, o.distance);
        }
    }

    public synchronized double shortestDistance(String source, String destination) {
        if (!adjList.containsKey(source) || !adjList.containsKey(destination)) {
            return -1.0;
        }
        if (source.equals(destination)) {
            return 0.0;
        }

        Map<String, Double> dist = new HashMap<>();
        for (String node : adjList.keySet()) {
            dist.put(node, Double.POSITIVE_INFINITY);
        }

        PriorityQueue<NodeDistance> pq = new PriorityQueue<>();
        dist.put(source, 0.0);
        pq.add(new NodeDistance(0.0, source));

        while (!pq.isEmpty()) {
            NodeDistance top = pq.poll();
            double currentDist = top.distance;
            String currentLoc = top.location;

            if (currentDist > dist.get(currentLoc)) {
                continue;
            }

            if (currentLoc.equals(destination)) {
                return currentDist;
            }

            List<Edge> neighbors = adjList.get(currentLoc);
            if (neighbors != null) {
                for (Edge neighbor : neighbors) {
                    double newDist = currentDist + neighbor.distance;
                    if (newDist < dist.get(neighbor.to)) {
                        dist.put(neighbor.to, newDist);
                        pq.add(new NodeDistance(newDist, neighbor.to));
                    }
                }
            }
        }

        return -1.0;
    }

    public synchronized PathResult shortestPath(String source, String destination) {
        if (!adjList.containsKey(source) || !adjList.containsKey(destination)) {
            return new PathResult(-1.0, Collections.emptyList());
        }

        if (source.equals(destination)) {
            return new PathResult(0.0, Collections.singletonList(source));
        }

        Map<String, Double> dist = new HashMap<>();
        Map<String, String> parent = new HashMap<>();
        for (String node : adjList.keySet()) {
            dist.put(node, Double.POSITIVE_INFINITY);
        }

        PriorityQueue<NodeDistance> pq = new PriorityQueue<>();
        dist.put(source, 0.0);
        pq.add(new NodeDistance(0.0, source));

        while (!pq.isEmpty()) {
            NodeDistance top = pq.poll();
            double currentDist = top.distance;
            String currentLoc = top.location;

            if (currentDist > dist.get(currentLoc)) {
                continue;
            }

            if (currentLoc.equals(destination)) {
                List<String> path = new ArrayList<>();
                String curr = destination;
                while (!curr.equals(source)) {
                    path.add(curr);
                    curr = parent.get(curr);
                }
                path.add(source);
                Collections.reverse(path);
                return new PathResult(currentDist, path);
            }

            List<Edge> neighbors = adjList.get(currentLoc);
            if (neighbors != null) {
                for (Edge neighbor : neighbors) {
                    double newDist = currentDist + neighbor.distance;
                    if (newDist < dist.get(neighbor.to)) {
                        dist.put(neighbor.to, newDist);
                        parent.put(neighbor.to, currentLoc);
                        pq.add(new NodeDistance(newDist, neighbor.to));
                    }
                }
            }
        }

        return new PathResult(-1.0, Collections.emptyList());
    }

    public synchronized List<String> getNodes() {
        List<String> nodes = new ArrayList<>(adjList.keySet());
        Collections.sort(nodes);
        return nodes;
    }

    public synchronized List<GraphEdge> getUndirectedEdges() {
        List<GraphEdge> edges = new ArrayList<>();
        for (Map.Entry<String, List<Edge>> entry : adjList.entrySet()) {
            String from = entry.getKey();
            for (Edge edge : entry.getValue()) {
                String to = edge.to;
                if (from.compareTo(to) < 0) {
                    edges.add(new GraphEdge(from, to, edge.distance));
                }
            }
        }
        Collections.sort(edges);
        return edges;
    }

    public synchronized Map<String, List<Edge>> getAdjacencyList() {
        Map<String, List<Edge>> sortedMap = new HashMap<>();
        for (Map.Entry<String, List<Edge>> entry : adjList.entrySet()) {
            List<Edge> neighbors = new ArrayList<>(entry.getValue());
            neighbors.sort(Comparator.comparing(e -> e.to));
            sortedMap.put(entry.getKey(), neighbors);
        }
        return sortedMap;
    }
}
