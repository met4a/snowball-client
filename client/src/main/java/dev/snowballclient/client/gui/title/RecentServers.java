package dev.snowballclient.client.gui.title;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.snowballclient.client.config.JsonConfigFile;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The servers this player joined last, newest first, so the main menu can go straight back to them. */
public final class RecentServers {
	private static final Logger LOGGER = LogManager.getLogger("SnowballClient/RecentServers");
	private static final int SCHEMA_VERSION = 1;
	static final int MAX = 5;

	public record Server(String name, String address) {
	}

	private final JsonConfigFile file;
	private final List<Server> servers = new ArrayList<>();

	public RecentServers(Path file) {
		this.file = new JsonConfigFile(file, SCHEMA_VERSION);
	}

	public void load() {
		servers.clear();
		JsonElement list = file.load().data().get("servers");
		if (list == null || !list.isJsonArray()) return;
		for (JsonElement e : list.getAsJsonArray()) {
			if (!e.isJsonObject() || servers.size() == MAX) continue;
			String address = text(e.getAsJsonObject(), "address");
			if (!address.isEmpty()) servers.add(new Server(text(e.getAsJsonObject(), "name"), address));
		}
	}

	public List<Server> list() {
		return Collections.unmodifiableList(servers);
	}

	/** Puts a server the player has just joined at the top and saves the list. */
	public void joined(String name, String address) {
		if (address == null || address.trim().isEmpty()) return;
		servers.removeIf(s -> s.address().equalsIgnoreCase(address));
		servers.add(0, new Server(name == null ? "" : name, address));
		while (servers.size() > MAX) servers.remove(servers.size() - 1);
		JsonArray list = new JsonArray();
		for (Server s : servers) {
			JsonObject o = new JsonObject();
			o.addProperty("name", s.name());
			o.addProperty("address", s.address());
			list.add(o);
		}
		JsonObject root = new JsonObject();
		root.add("servers", list);
		try {
			file.save(root);
		} catch (IOException e) {
			LOGGER.warn("Could not save the recent servers", e);
		}
	}

	private static String text(JsonObject o, String key) {
		JsonElement e = o.get(key);
		return e instanceof JsonPrimitive p && p.isString() ? p.getAsString().trim() : "";
	}
}
