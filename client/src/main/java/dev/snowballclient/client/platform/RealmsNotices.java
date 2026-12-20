package dev.snowballclient.client.platform;

import com.mojang.realmsclient.RealmsAvailability;
import com.mojang.realmsclient.dto.RealmsNotification;
import com.mojang.realmsclient.gui.RealmsDataFetcher;
import com.mojang.realmsclient.gui.task.DataFetcher;
import net.minecraft.client.Minecraft;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * What the icons beside Realms on Minecraft's title screen tell: invitations, news and notices. Asks
 * the same services as often as the game does, and leaves invitations and news out when the player
 * has turned Realms notifications off.
 */
final class RealmsNotices {
	private final CompletableFuture<Boolean> available = RealmsAvailability.get().thenApply(r -> r.type() == RealmsAvailability.Type.SUCCESS);
	private DataFetcher.Subscription subscription;
	private boolean everything;
	private int invites;
	private boolean news;
	private boolean unseen;

	void tick() {
		if (!available.getNow(false)) return;
		boolean all = Minecraft.getInstance().options.realmsNotifications().get();
		if (subscription == null || all != everything) subscribe(all);
		subscription.tick();
	}

	private void subscribe(boolean all) {
		RealmsDataFetcher fetcher = Minecraft.getInstance().realmsDataFetcher();
		everything = all;
		invites = 0;
		news = false;
		subscription = fetcher.dataFetcher.createSubscription();
		subscription.subscribe(fetcher.notificationsTask, this::notices);
		if (!all) return;
		subscription.subscribe(fetcher.pendingInvitesTask, count -> invites = count);
		subscription.subscribe(fetcher.newsTask, latest -> {
			fetcher.newsManager.updateUnreadNews(latest);
			news = fetcher.newsManager.hasUnreadNews();
		});
	}

	private void notices(List<RealmsNotification> list) {
		unseen = false;
		for (RealmsNotification notice : list) unseen |= !notice.seen();
	}

	/** The most pressing of them in a word or two, or null. */
	String text() {
		if (invites > 0) return invites == 1 ? "1 invite" : invites + " invites";
		if (unseen) return "New notice";
		return news ? "News" : null;
	}
}
