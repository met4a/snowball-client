package dev.snowballclient.client.platform;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import com.mojang.authlib.minecraft.MinecraftProfileTexture.Type;
import dev.snowballclient.client.SnowballClient;
import dev.snowballclient.client.gui.title.Scenery;
import dev.snowballclient.client.mixin.TextureManagerAccessor;
import dev.snowballclient.client.ui.TitleActions;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The signed-in player's own skin and cape for the main menu on Minecraft 1.8.9, fetched in the
 * background once a session. Until they arrive the player is made of snow. Render thread: the request to
 * Mojang and the game's texture downloads hand their results back to it.
 */
final class LegacyOwnSkin {
	/** The download reports only success, so one that has taken this long counts as failed. */
	private static final long PATIENCE_NS = 20_000_000_000L;

	private static TitleActions.SkinState state;
	private static long startedAt;
	/** Which fetch is current; an answer to an older one is dropped. */
	private static int attempt;
	/** Textures asked for that have not arrived. A failed download stays registered, so asking again needs them gone. */
	private static final List<Identifier> pending = new ArrayList<>();
	private static Identifier skin;
	private static Identifier cape;
	private static boolean slim;
	private static Identifier snow;

	private LegacyOwnSkin() {
	}

	/** Starts fetching the skin, unless that has been done. */
	static void load() {
		if (state == null) fetch();
	}

	static void retry() {
		if (state() != TitleActions.SkinState.FAILED) return;
		MinecraftClient mc = MinecraftClient.getInstance();
		for (Identifier id : pending) {
			mc.getTextureManager().close(id);
			((TextureManagerAccessor) mc.getTextureManager()).snowball$textures().remove(id);
		}
		pending.clear();
		fetch();
	}

	private static void fetch() {
		MinecraftClient mc = MinecraftClient.getInstance();
		GameProfile profile = mc.getSession().getProfile();
		int which = ++attempt;
		state = TitleActions.SkinState.LOADING;
		startedAt = System.nanoTime();
		skin = null;
		cape = null;
		Thread thread = new Thread(() -> {
			Map<Type, MinecraftProfileTexture> textures = Map.of();
			try {
				textures = mc.getSessionService().getTextures(mc.getSessionService().fillProfileProperties(profile, false), false);
			} catch (RuntimeException e) {
				SnowballClient.LOGGER.warn("Could not ask Mojang for your skin: {}", e.toString());
			}
			Map<Type, MinecraftProfileTexture> found = textures;
			mc.submit(() -> show(which, found));
		}, "Snowball skin");
		thread.setDaemon(true);
		thread.start();
	}

	private static void show(int which, Map<Type, MinecraftProfileTexture> textures) {
		if (which != attempt) return;
		MinecraftProfileTexture worn = textures.get(Type.SKIN);
		if (worn == null) {
			state = TitleActions.SkinState.FAILED;
			return;
		}
		request(which, worn, Type.SKIN);
		MinecraftProfileTexture back = textures.get(Type.CAPE);
		if (back != null) request(which, back, Type.CAPE);
	}

	/** One texture through the game's skin cache, which answers at once or later from its download thread. */
	private static void request(int which, MinecraftProfileTexture texture, Type type) {
		MinecraftClient mc = MinecraftClient.getInstance();
		Identifier id = new Identifier("skins/" + texture.getHash());
		if (mc.getTextureManager().getTexture(id) == null) pending.add(id);
		mc.getSkinProvider().loadSkin(texture, type, (kind, loaded, details) -> mc.submit(() -> {
			if (which != attempt) return;
			pending.remove(loaded);
			if (kind == Type.CAPE) {
				cape = loaded;
				return;
			}
			skin = loaded;
			slim = "slim".equals(details.getMetadata("model"));
			state = TitleActions.SkinState.READY;
		}));
	}

	static TitleActions.SkinState state() {
		if (state == TitleActions.SkinState.LOADING && System.nanoTime() - startedAt > PATIENCE_NS) state = TitleActions.SkinState.FAILED;
		return state == null ? TitleActions.SkinState.LOADING : state;
	}

	/** What to draw now: the player's skin, the default one if it could not be loaded, snow until that is known. */
	static Identifier skin() {
		return switch (state()) {
			case LOADING -> snow();
			case READY -> skin;
			case FAILED -> DefaultSkinHelper.getTexture(id());
		};
	}

	/** Whether the skin is made for the three pixel wide arms. */
	static boolean slim() {
		return switch (state()) {
			case LOADING -> false;
			case READY -> slim;
			case FAILED -> "slim".equals(DefaultSkinHelper.getModel(id()));
		};
	}

	/** The player's cape, or null. */
	static Identifier cape() {
		return state() == TitleActions.SkinState.READY ? cape : null;
	}

	/** The account's id, or the one Minecraft makes up from the name when playing offline. */
	private static UUID id() {
		return PlayerEntity.getUuidFromProfile(MinecraftClient.getInstance().getSession().getProfile());
	}

	private static Identifier snow() {
		if (snow == null) snow = LegacyTextures.id(LegacyTextures.INSTANCE.upload("dynamic/title/snow_skin", 64, 64, Scenery.snowSkin()));
		return snow;
	}
}
