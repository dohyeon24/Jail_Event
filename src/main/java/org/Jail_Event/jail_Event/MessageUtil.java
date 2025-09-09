package org.Jail_Event.jail_Event;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Map;

public class MessageUtil {

    private final JavaPlugin plugin;

    public MessageUtil(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    private String applyVars(String raw, Map<String, String> vars) {
        if (raw == null) return "";
        if (vars == null || vars.isEmpty()) return raw;
        String s = raw;
        for (Map.Entry<String, String> e : vars.entrySet()) {
            s = s.replace("{" + e.getKey() + "}", e.getValue());
        }
        return s;
    }

    public Component msg(String path, String def, Map<String, String> vars) {
        String raw = plugin.getConfig().getString(path, def);
        raw = applyVars(raw, vars);
        return LegacyComponentSerializer.legacyAmpersand().deserialize(raw);
    }

    public Component msg(String path, String def) {
        return msg(path, def, null);
    }
}
