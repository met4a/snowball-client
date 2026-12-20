package dev.snowballclient.client.platform;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.yggdrasil.ProfileResult;
import dev.snowballclient.client.gui.title.Scenery;
import dev.snowballclient.client.ui.TitleActions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerSkin;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * The signed-in player's own skin for the main menu. The profile and the skin are fetched in the
 * background, once a session; until they arrive the player is made of snow. Render thread.
 */
final class OwnSkin {
	private static CompletableFuture<Optional<PlayerSkin>> loading;
	private static PlayerSkin snow;

	private OwnSkin() {
	}

	/** Starts fetching the skin, unless that has been done. */
	static void load() {
		// The game asks Mojang for this profile as it starts; waiting for the answer must not hold up a frame.
		if (loading == null) loading = fetch(Minecraft.getInstance()::getGameProfile);
	}

	static void retry() {
		if (state() != TitleActions.SkinState.FAILED) return;
		Minecraft mc = Minecraft.getInstance();
		UUID id = mc.getUser().getProfileId();
		loading = fetch(() -> {
			ProfileResult result = mc.services().sessionService().fetchProfile(id, true);
			return result == null ? null : result.profile();
		});
	}

	private static CompletableFuture<Optional<PlayerSkin>> fetch(Supplier<GameProfile> profile) {
		Minecraft mc = Minecraft.getInstance();
		return CompletableFuture.supplyAsync(profile, Util.ioPool())
				// Without textures the profile is only the name from the launcher: Mojang could not be asked.
				.thenComposeAsync(p -> p == null || !p.properties().containsKey("textures")
						? CompletableFuture.completedFuture(Optional.<PlayerSkin>empty())
						: mc.getSkinManager().get(p), mc)
				.exceptionally(e -> Optional.empty());
	}

	static TitleActions.SkinState state() {
		if (loading == null || !loading.isDone()) return TitleActions.SkinState.LOADING;
		return loading.join().isPresent() ? TitleActions.SkinState.READY : TitleActions.SkinState.FAILED;
	}

	/** What to draw now: the player's skin, the default one if it could not be loaded, snow until that is known. */
	static PlayerSkin get() {
		UUID id = Minecraft.getInstance().getUser().getProfileId();
		PlayerSkin skin = switch (state()) {
			case LOADING -> snow();
			case READY -> loading.join().orElseThrow();
			case FAILED -> DefaultPlayerSkin.get(id);
		};
		return SkinOverrides.apply(id, skin);
	}

	private static PlayerSkin snow() {
		if (snow == null) {
			Identifier path = MinecraftTextures.id(MinecraftTextures.INSTANCE.upload("dynamic/title/snow_skin", 64, 64, Scenery.snowSkin()));
			PlayerSkin shape = DefaultPlayerSkin.getDefaultSkin();
			snow = new PlayerSkin(new ClientAsset.ResourceTexture(path, path), null, null, shape.model(), true);
		}
		return snow;
	}
}
