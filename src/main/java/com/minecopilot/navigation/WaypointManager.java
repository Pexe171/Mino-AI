package com.minecopilot.navigation;

import com.google.gson.JsonObject;
import com.minecopilot.util.Json;

import java.util.ArrayList;
import java.util.List;

/** Marcadores e coordenadas anotadas pelo jogador ou pela IA. */
public final class WaypointManager {
    public record Waypoint(String name, int x, int y, int z, String dimension, long createdAt) {
        public JsonObject toJson() {
            JsonObject o = Json.object();
            o.addProperty("nome", name);
            o.addProperty("x", x);
            o.addProperty("y", y);
            o.addProperty("z", z);
            o.addProperty("dimensao", dimension);
            o.addProperty("criado", createdAt);
            return o;
        }
    }

    private final java.util.Map<java.util.UUID,WaypointManager> owners = new java.util.HashMap<>();

    public WaypointManager forOwner(java.util.UUID id) {
        return owners.computeIfAbsent(id, ignored -> new WaypointManager());
    }

    private final List<Waypoint> waypoints = new ArrayList<>();

    public synchronized Waypoint add(String name, int x, int y, int z, String dimension) {
        Waypoint w = new Waypoint(name, x, y, z, dimension, System.currentTimeMillis());
        waypoints.add(w);
        return w;
    }

    public synchronized List<Waypoint> all() {
        return List.copyOf(waypoints);
    }

    public synchronized boolean remove(String name) {
        return waypoints.removeIf(w -> w.name().equalsIgnoreCase(name));
    }

    public synchronized Waypoint nearest(int x, int z, String dimension) {
        Waypoint best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Waypoint w : waypoints) {
            if (!w.dimension().equals(dimension)) continue;
            double d = Math.hypot(w.x() - x, w.z() - z);
            if (d < bestDistance) {
                bestDistance = d;
                best = w;
            }
        }
        return best;
    }
}
