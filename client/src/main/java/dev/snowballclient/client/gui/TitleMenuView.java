package dev.snowballclient.client.gui;

import dev.snowballclient.client.SnowballClient;
import dev.snowballclient.client.emote.Emote;
import dev.snowballclient.client.gui.anim.FrameClock;
import dev.snowballclient.client.gui.anim.Smoothed;
import dev.snowballclient.client.gui.anim.Spring;
import dev.snowballclient.client.gui.icons.Icons;
import dev.snowballclient.client.gui.icons.LineIcon;
import dev.snowballclient.client.gui.smooth.SmoothShapes;
import dev.snowballclient.client.gui.snowglass.GlassPanel;
import dev.snowballclient.client.gui.snowglass.MaterialLevel;
import dev.snowballclient.client.gui.theme.Theme;
import dev.snowballclient.client.gui.title.RecentServers;
import dev.snowballclient.client.gui.title.Snowfall;
import dev.snowballclient.client.gui.title.TitleArt;
import dev.snowballclient.client.gui.title.Turntable;
import dev.snowballclient.client.hud.GuiDraw;
import dev.snowballclient.client.module.ModuleRegistry;
import dev.snowballclient.client.ui.Canvas;
import dev.snowballclient.client.ui.Keys;
import dev.snowballclient.client.ui.PlayerScene;
import dev.snowballclient.client.ui.Target;
import dev.snowballclient.client.ui.TitleActions;
import dev.snowballclient.client.ui.UiTexture;
import dev.snowballclient.client.ui.View;

import java.util.ArrayList;
import java.util.List;

import static dev.snowballclient.client.gui.ToggleWidget.scaleAlpha;

/**
 * Snowball's main menu, shown instead of Minecraft's title screen: you, in your own skin, standing on
 * top of a giant snowball at night while it snows. Drag to spin the player (which stirs the snow),
 * scroll to zoom, double-click to go back. The list on the left is marked by a small snowball that
 * rolls to whatever you point at. Every entry opens the game's own screen, so nothing the player could
 * do before is lost. Turn it off under Menu &amp; Accessibility to get the vanilla title screen back.
 */
public final class TitleMenuView extends View {
	private static final int RED = 0xFFFF7A70;
	private static final String DISCLAIMER = "Not affiliated with Mojang or Microsoft";

	private static final int MARK = 20;
	private static final int ROLLER = 11;
	/** Room left of the list for the rolling snowball. */
	private static final int GUTTER = 18;
	private static final int LIST_W = 134;
	private static final int CARD_W = 120;
	private static final int CARD_HEAD = 18;
	private static final int SERVER_H = 25;
	private static final int MAX_SERVERS = 3;
	private static final int ICON = 20;
	private static final int PLATE_H = 17;
	/** The least room the player needs between the list and the server card. */
	private static final int PLAYER_ROOM = 112;
	/** The player's height with a raised arm, in blocks. */
	private static final float STATURE = 2.15f;
	/** Zooming moves towards this height on the player, in blocks above the feet. */
	private static final float EYE = 1.35f;
	private static final long DOUBLE_CLICK_NS = 300_000_000L;
	private static final float WAVE_AFTER = 0.9f;

	/** The player waves once, the first time they are seen. */
	private static boolean greeted;

	private enum Kind {
		/** Singleplayer, Multiplayer: the first choices, in large type. */
		PRIMARY,
		/** The rest of the list. */
		ROW,
		/** A square button with a tooltip. */
		ICON,
		/** A server on the card. */
		SERVER,
		/** The name under the player, which opens the skin changer. */
		PLATE,
		/** The line at the bottom right, which opens the credits. */
		CREDITS,
		/** The player. */
		PLAYER
	}

	private final class Item implements Target {
		private final Kind kind;
		private final String label;
		private final LineIcon icon;
		private final String tooltip;
		private final Runnable action;
		private final Smoothed hover = new Smoothed(0f);
		private String blocked;
		private int tone;
		/** The label and the line under it, shortened to fit once the font is known. */
		private String shown;
		private String detail;
		private String shownDetail;
		/** When it comes in, counted from the first. */
		private int order;
		private boolean hidden;
		private boolean hovered;
		private boolean focused;
		private int x;
		private int y;
		private int w;
		private int h;

		private Item(Kind kind, String label, LineIcon icon, String tooltip, Runnable action) {
			this.kind = kind;
			this.label = label;
			this.icon = icon;
			this.tooltip = tooltip;
			this.action = action;
		}

		private void place(int x, int y, int w, int h) {
			this.x = x;
			this.y = y;
			this.w = w;
			this.h = h;
		}

		private boolean contains(double mx, double my) {
			return !hidden && mx >= x && mx < x + w && my >= y && my < y + h;
		}

		@Override
		public int x() {
			return x;
		}

		@Override
		public int y() {
			return y;
		}

		@Override
		public int width() {
			return w;
		}

		@Override
		public int height() {
			return h;
		}

		@Override
		public String label() {
			return label != null ? label : tooltip;
		}

		@Override
		public String hint() {
			if (blocked != null) return blocked;
			return label != null ? tooltip : null;
		}

		@Override
		public boolean visible() {
			return !hidden;
		}

		@Override
		public boolean hovered() {
			return hovered;
		}

		@Override
		public boolean focused() {
			return focused;
		}

		@Override
		public void focus(boolean value) {
			focused = value;
		}

		@Override
		public void press() {
			if (blocked == null) action.run();
		}

		@Override
		public boolean key(int key) {
			return kind == Kind.PLAYER && playerKey(key);
		}
	}

	private final SnowballClient client;
	private final Theme theme;
	private final TitleActions actions;
	private final FrameClock clock = new FrameClock();
	private final Smoothed fade = new Smoothed(0f);
	private final Turntable table = new Turntable();
	private final Snowfall snow = new Snowfall(System.nanoTime());
	private final Snowfall.Pen flakes = this::drawFlake;
	private final PlayerScene scene = new PlayerScene();
	private final Smoothed headYaw = new Smoothed(0f);
	private final Smoothed headPitch = new Smoothed(0f);
	private final Spring rollTo = new Spring(0.34f, 0.8f, 0f);
	private final List<Item> items = new ArrayList<>();
	/** The entries the snowball rolls between. */
	private final List<Item> list = new ArrayList<>();

	private Item player;
	private Item plate;
	/** Null where this version of the game has no cosmetics. */
	private Item cosmetics;
	private Item retry;
	private Item credits;
	private Item realms;
	private Item friends;
	private Item marked;
	private String cardTitle;
	private int cardX;
	private int cardY;
	private int cardH;
	private int margin;
	private int centre;
	private int ground;
	private float unit;
	private double measuredDensity;
	private boolean measuredSmooth;
	private String version = "";
	/** Where the disclaimer starts when it is plain text (no credits to open), or -1 when it does not fit. */
	private int disclaimerX = -1;
	/** How far the snowball has rolled, in GUI units, and where it was last frame. */
	private float rolled;
	private float rollerAt = Float.NaN;
	private float time;
	/** Seconds since the menu appeared, at the menu's animation speed: the entries come in one after another. */
	private float age;
	private float waveStart = -1f;
	private double dragX;
	private double dragY;
	private double pressX;
	private double pressY;
	private boolean pressed;
	private boolean moved;
	private long lastClick;
	private int lookX;
	private int lookY;
	private float stillFor;
	/** The canvas and opacity of the frame being drawn, for the snowflakes. */
	private Canvas canvas;
	private double density;
	private float alpha;

	public TitleMenuView(SnowballClient client, TitleActions actions) {
		super("Snowball Client");
		this.client = client;
		this.actions = actions;
		this.theme = client.theme();
		fade.setTarget(1f);
	}

	@Override
	public boolean showsPanorama() {
		return true;
	}

	/** The main menu never leans or moves, whatever 3D Menus is set to. */
	@Override
	protected boolean allowsDepth() {
		return false;
	}

	@Override
	public List<? extends Target> targets() {
		return items;
	}

	@Override
	public void tick() {
		actions.tick();
	}

	// ---- Layout ----

	@Override
	protected void init() {
		String wasMarked = marked == null ? null : marked.label;
		items.clear();
		list.clear();
		margin = Math.max(12, width / 32);
		ground = Math.round(height * 0.8f);
		String blocked = actions.multiplayerBlockedReason();

		layoutList(blocked);
		layoutCorner();
		int right = layoutServers(blocked);
		// Between the list and the card; with no card, in the middle of the space that leaves.
		centre = (margin + LIST_W + right) / 2;
		unit = (ground - margin - ICON - 4) / STATURE;
		layoutPlayer();
		if (actions.credits() != null) credits = add(new Item(Kind.CREDITS, DISCLAIMER, null, "Credits and attribution", actions.credits()));

		marked = list.get(0);
		for (Item item : list) if (item.label.equals(wasMarked)) marked = item;
		rollTo.snap(marked.y + marked.h / 2f);
		rollerAt = Float.NaN;
		measuredDensity = 0;
	}

	private Item add(Item item) {
		item.order = items.size();
		items.add(item);
		return item;
	}

	private void layoutList(String blocked) {
		realms = null;
		if (actions.demo()) {
			list.add(new Item(Kind.PRIMARY, "Play Demo World", null, null, actions::playDemo));
			Item reset = new Item(Kind.ROW, "Reset Demo World", null, null, actions::resetDemo);
			if (!actions.demoStarted()) reset.blocked = "There is no demo world to reset yet.";
			list.add(reset);
		} else {
			list.add(new Item(Kind.PRIMARY, "Singleplayer", null, null, actions::singleplayer));
			Item multiplayer = new Item(Kind.PRIMARY, "Multiplayer", null, null, actions::multiplayer);
			multiplayer.blocked = blocked;
			list.add(multiplayer);
			if (actions.hasRealms()) {
				realms = new Item(Kind.ROW, "Realms", null, null, actions::realms);
				realms.blocked = blocked;
				list.add(realms);
			}
		}
		Item snowball = new Item(Kind.ROW, "Snowball Menu", null, "Modules, HUD and everything else Snowball adds", this::openSnowballMenu);
		snowball.tone = theme.accent();
		list.add(snowball);
		Runnable mods = actions.mods();
		if (mods != null) list.add(new Item(Kind.ROW, "Mods", null, actions.modCount() + " mods are loaded", mods));
		list.add(new Item(Kind.ROW, "Options", null, null, actions::options));
		Item quit = new Item(Kind.ROW, "Quit Game", null, null, actions::quit);
		quit.tone = RED;
		list.add(quit);

		int primaries = 0;
		for (Item item : list) if (item.kind == Kind.PRIMARY) primaries++;
		int rows = list.size() - primaries;
		int top = margin + MARK + 10;
		int bottom = height - 26;
		int large = 25;
		int small = 18;
		int gap = 6;
		while (primaries * large + gap + rows * small > bottom - top && small > 12) {
			small--;
			large--;
		}
		int tall = primaries * large + gap + rows * small;
		int y = top + Math.max(0, Math.round((bottom - top - tall) * 0.6f));
		for (Item item : list) {
			boolean primary = item.kind == Kind.PRIMARY;
			item.place(margin, y, LIST_W, primary ? large : small);
			y += item.h;
			if (primary && --primaries == 0) y += gap;
			add(item);
		}
	}

	/** Top right: the game's and the menu's small settings. */
	private void layoutCorner() {
		List<Item> corner = new ArrayList<>();
		Runnable open = actions.friends();
		friends = open == null ? null : new Item(Kind.ICON, null, LineIcon.PLAYERS, "Friends", open);
		if (friends != null) corner.add(friends);
		corner.add(new Item(Kind.ICON, null, LineIcon.PALETTE, "Menu appearance", this::openInterfaceSettings));
		corner.add(new Item(Kind.ICON, null, LineIcon.WORLD, "Language", actions::language));
		if (actions.hasAccessibility()) corner.add(new Item(Kind.ICON, null, LineIcon.ACCESSIBILITY, "Accessibility", actions::accessibility));
		int x = width - margin - corner.size() * ICON - (corner.size() - 1) * 4;
		for (Item item : corner) {
			item.place(x, margin, ICON, ICON);
			add(item);
			x += ICON + 4;
		}
	}

	/** The card of servers on the right, if there are any and there is room; returns where the player's space ends. */
	private int layoutServers(String blocked) {
		cardTitle = null;
		int left = width - margin - CARD_W;
		boolean wanted = ModuleRegistry.INTERFACE == null || ModuleRegistry.INTERFACE.menuServers.isOn();
		if (!wanted || actions.demo() || left - (margin + LIST_W) < PLAYER_ROOM) return width - margin;
		List<RecentServers.Server> servers = actions.servers();
		int count = Math.min(MAX_SERVERS, servers.size());
		if (count == 0) return width - margin;
		cardTitle = actions.serversAreRecent() ? "Jump back in" : "Your servers";
		cardX = left;
		cardH = CARD_HEAD + count * SERVER_H + 5;
		// Clear of the hill, which the glass would not show through.
		cardY = Math.max(margin + ICON + 8, ground - 12 - cardH);
		for (int i = 0; i < count; i++) {
			RecentServers.Server server = servers.get(i);
			String name = server.name().isEmpty() ? server.address() : server.name();
			if (!actions.showsAddresses() && server.name().isEmpty()) name = "Hidden address";
			Item item = new Item(Kind.SERVER, name, null, "Join " + name, () -> actions.join(server));
			item.blocked = blocked;
			item.detail = actions.showsAddresses() && !server.name().isEmpty() ? server.address() : null;
			item.place(cardX + 4, cardY + CARD_HEAD + i * SERVER_H, CARD_W - 8, SERVER_H);
			add(item);
		}
		return left;
	}

	/** The player and, under them, their name with what changes their looks. */
	private void layoutPlayer() {
		// Wide enough for the longest reach at full zoom, so the area only changes with the window.
		int half = Math.min(Math.round(unit * 1.8f), Math.min(centre, width - centre));
		scene.x = centre - half;
		scene.width = half * 2;
		scene.y = 0;
		scene.height = height;
		player = add(new Item(Kind.PLAYER, "Your player", null, "Left and Right turn the player, Page Up and Page Down zoom, Home resets", this::wave));
		int reach = Math.round(unit * 0.62f);
		player.place(centre - reach, Math.round(ground - unit * 2f), reach * 2, Math.round(unit * 2f));

		String name = actions.playerName();
		plate = add(new Item(Kind.PLATE, name, LineIcon.EDIT, "Signed in as " + name + ". Click to change your skin.", this::openSkins));
		cosmetics = ModuleRegistry.COSMETICS == null ? null : add(new Item(Kind.ICON, null, LineIcon.STAR, "Capes and cosmetics", this::openCosmetics));
		retry = add(new Item(Kind.ICON, null, LineIcon.REFRESH, "Your skin could not be loaded. Click to try again.", actions::retrySkin));
		retry.hidden = true;
	}

	/** Places and shortens what depends on how wide text is. Done again only when the font or its size changes. */
	private void measure(Canvas c) {
		boolean smooth = UiText.smooth(c);
		if (measuredDensity == UiText.density() && measuredSmooth == smooth) return;
		measuredDensity = UiText.density();
		measuredSmooth = smooth;
		for (Item item : items) {
			if (item.kind != Kind.SERVER) continue;
			item.shown = UiText.fit(c, item.label, UiText.UI_SMALL, item.w - 16);
			if (item.detail != null) item.shownDetail = UiText.fit(c, item.detail, UiText.DETAIL, item.w - 16);
		}
		plate.shown = UiText.fit(c, plate.label, UiText.UI_SMALL, 90);
		int plateW = 8 + UiText.width(c, plate.shown, UiText.UI_SMALL) + 6 + 8 + 8;
		int x = centre - (plateW + (cosmetics == null ? 0 : 4 + PLATE_H)) / 2;
		int y = ground + Math.round((height - ground) * 0.28f);
		plate.place(x, y, plateW, PLATE_H);
		if (cosmetics != null) cosmetics.place(x + plateW + 4, y, PLATE_H, PLATE_H);
		retry.place(x - 4 - PLATE_H, y, PLATE_H, PLATE_H);

		version = "Snowball Client " + client.version() + "  ·  Minecraft " + actions.minecraftVersion() + (actions.demo() ? " Demo" : "") + (actions.modded() ? " (modded)" : "");
		// Both footer lines share one row, so on a narrow window the disclaimer gives way first.
		boolean both = margin * 2 + UiText.width(c, version, UiText.DETAIL) + 10 + UiText.width(c, DISCLAIMER, UiText.DETAIL) <= width;
		// Where the game has no credits screen the disclaimer is still shown, as plain text.
		disclaimerX = credits == null && both ? width - margin - UiText.width(c, DISCLAIMER, UiText.DETAIL) : -1;
		if (credits == null) return;
		credits.shown = both ? DISCLAIMER : "Credits";
		int creditsW = UiText.width(c, credits.shown, UiText.DETAIL);
		int line = Math.round(UiText.lineHeight(c, UiText.DETAIL));
		credits.place(width - margin - creditsW, height - 8 - line, creditsW, line + 4);
	}

	/** GUI-space centre of the button with this label or tooltip; used by the automated in-game test. */
	public double[] buttonCenter(String name) {
		for (Item item : items) {
			if (name.equals(item.label) || name.equals(item.tooltip)) return new double[]{item.x + item.w / 2.0, item.y + item.h / 2.0};
		}
		throw new IllegalArgumentException("No main menu button called " + name);
	}

	// ---- What the entries do ----

	private void openSnowballMenu() {
		host.open(new RadialMenuView(client));
	}

	private void openSkins() {
		host.open(new SkinsView(client));
	}

	private void openCosmetics() {
		host.open(new CosmeticsView(client, ModuleRegistry.COSMETICS));
	}

	private void openInterfaceSettings() {
		if (ModuleRegistry.INTERFACE != null) host.open(new ModuleSettingsView(ModuleRegistry.INTERFACE, client));
	}

	private void wave() {
		if (waveStart < 0f) waveStart = time;
	}

	private boolean playerKey(int key) {
		switch (key) {
			case Keys.LEFT -> table.turn(-30f);
			case Keys.RIGHT -> table.turn(30f);
			case Keys.PAGE_UP -> table.zoomBy(1);
			case Keys.PAGE_DOWN -> table.zoomBy(-1);
			case Keys.HOME -> table.reset();
			default -> {
				return false;
			}
		}
		return true;
	}

	// ---- Drawing ----

	@Override
	public void renderBackground(Canvas c, int mouseX, int mouseY, float partialTick) {
		actions.drawBackdrop(c, partialTick);
	}

	@Override
	public void render(Canvas c, int mouseX, int mouseY, float partialTick) {
		if (ModuleRegistry.INTERFACE != null && !ModuleRegistry.INTERFACE.customMainMenu.isOn()) {
			actions.showVanillaTitle();
			return;
		}
		float dt = clock.tick();
		time += dt;
		age = theme.motion() <= 0f ? 10f : age + dt * theme.motion();
		alpha = fade.update(dt, theme.motion() * 10f);
		canvas = c;
		density = c.guiScale();
		UiText.setDensity(density);
		TitleArt.prepare(host.textures(), density, width, height, centre, ground, unit, MARK, ROLLER, theme.accent());
		measure(c);

		TitleActions.SkinState skin = actions.skinState();
		retry.hidden = skin != TitleActions.SkinState.FAILED;
		Item told = null;
		for (int i = 0; i < items.size(); i++) {
			Item item = items.get(i);
			item.hovered = !table.held() && item.contains(mouseX, mouseY);
			if (item.kind != Kind.PLAYER && (item.hovered || (item.focused && !item.hidden && told == null))) told = item;
			item.hover.setTarget(item.hovered || item.focused ? 1f : 0f);
			item.hover.update(dt, theme.motion() * 16f);
		}

		drawScene(c, dt, mouseX, mouseY, skin);
		drawWordmark(c);
		drawList(c, dt);
		drawServers(c);
		for (int i = 0; i < items.size(); i++) {
			Item item = items.get(i);
			if (item.kind == Kind.ICON && !item.hidden) drawIconButton(c, item, shown(item));
		}
		drawPlate(c, skin);
		if (player.focused) focusRing(c, player, 8, alpha);
		drawFooter(c);
		if (told != null) drawTooltip(c, told);
		canvas = null;
	}

	/** How far the n-th piece of the menu has come in: 0 before it starts, 1 once it is in place. */
	private float appear(int n) {
		return Math.max(0f, Math.min(1f, (age - 0.08f - n * 0.035f) / 0.3f));
	}

	private float shown(Item item) {
		return alpha * appear(item.order);
	}

	private static int white(float a) {
		return Theme.withAlpha(0xFFFFFFFF, a);
	}

	private static void drawWhole(Canvas c, UiTexture texture, float x, float y, int argb) {
		c.drawTexture(texture, Math.round(x), Math.round(y), texture.width(), texture.height(), argb);
	}

	private void drawScene(Canvas c, float dt, int mouseX, int mouseY, TitleActions.SkinState skin) {
		boolean motion = theme.motion() > 0f;
		table.update(dt, motion);
		snow.update(dt, table.spin());
		float zoom = table.zoom();
		float feet = ground + EYE * unit * (zoom - 1f);
		float pixel = (float) (1 / density);

		c.push();
		c.scale(pixel, pixel);
		int h = (int) Math.round(height * density);
		c.drawTexture(TitleArt.night, 0, 0, (int) Math.round(width * density), h, white(alpha));
		c.drawTexture(TitleArt.side, 0, 0, TitleArt.side.width(), h, white(alpha));
		if (motion) snow.draw(false, width, height, flakes);
		c.pop();

		// The light, the hill and the shadow grow with the player, so zooming feels like stepping closer.
		c.push();
		c.translate(centre, feet);
		c.scale(zoom * pixel, zoom * pixel);
		// Around the middle of the player, who stands 1.8 blocks tall.
		drawWhole(c, TitleArt.halo, -TitleArt.halo.width() / 2f, (float) (-0.95f * unit * density) - TitleArt.halo.height() / 2f, white(alpha));
		drawWhole(c, TitleArt.hill, (float) (-centre * TitleArt.HILL_MARGIN * density), 0, white(alpha));
		// Seen more from above, the shadow is rounder.
		c.scale(1f, 1f + Math.max(0f, table.pitch()) / 32f);
		drawWhole(c, TitleArt.shadow, -TitleArt.shadow.width() / 2f, -TitleArt.shadow.height() / 2f, white(alpha));
		c.pop();

		look(dt, mouseX, mouseY, motion, feet, zoom);
		if (!greeted && motion && age > WAVE_AFTER && skin != TitleActions.SkinState.LOADING) {
			greeted = true;
			wave();
		}
		if (waveStart >= 0f && !Emote.WAVE.sample(time - waveStart, scene.pose)) waveStart = -1f;
		scene.feetX = centre;
		scene.feetY = feet;
		scene.unit = unit * zoom;
		scene.yaw = table.yaw();
		scene.pitch = table.pitch();
		scene.headYaw = headYaw.get();
		scene.headPitch = headPitch.get();
		scene.time = motion ? time : 0f;
		scene.spin = table.spin();
		actions.drawPlayer(c, scene);

		if (motion) {
			c.push();
			c.scale(pixel, pixel);
			snow.draw(true, width, height, flakes);
			c.pop();
		}
	}

	/** One snowflake, in screen pixels on a canvas already scaled to them. */
	private void drawFlake(float x, float y, int size, float strength) {
		drawWhole(canvas, TitleArt.FLAKE[size], (float) (x * density), (float) (y * density), white(strength * alpha));
	}

	/** The player looks at the mouse, and around once it has been still for a while. */
	private void look(float dt, int mouseX, int mouseY, boolean motion, float feet, float zoom) {
		stillFor = mouseX == lookX && mouseY == lookY ? stillFor + dt : 0f;
		lookX = mouseX;
		lookY = mouseY;
		float yaw;
		float pitch;
		if (motion && stillFor > 4f) {
			yaw = 16f * (float) Math.sin(time * 0.45f);
			pitch = 4f * (float) Math.sin(time * 0.7f + 1f);
		} else {
			float reach = unit * zoom * 2.4f;
			float facing = table.yaw() - 360f * Math.round(table.yaw() / 360f);
			yaw = (float) Math.toDegrees(Math.atan2(mouseX - centre, reach)) - facing;
			pitch = (float) Math.toDegrees(Math.atan2(mouseY - (feet - 1.62f * unit * zoom), reach)) - table.pitch();
			// Turned too far away to see the mouse, or held by it: straight ahead.
			if (Math.abs(yaw) > 110f || table.held()) yaw = pitch = 0f;
		}
		headYaw.setTarget(Math.max(-42f, Math.min(42f, yaw)));
		headPitch.setTarget(Math.max(-28f, Math.min(28f, pitch)));
		headYaw.update(dt, theme.motion() * 7f);
		headPitch.update(dt, theme.motion() * 7f);
	}

	/** The y that centres a line of text in a row. */
	private static int lineY(Canvas c, int y, int h, UiText.Kind kind) {
		return y + h / 2 - Math.round(UiText.lineHeight(c, kind) / 2f) + 1;
	}

	private void drawWordmark(Canvas c) {
		float a = alpha * appear(0);
		if (a <= 0f) return;
		drawBall(c, TitleArt.mark, TitleArt.markDents, margin + MARK / 2f, margin + MARK / 2f, -0.4f, a);
		int x = margin + MARK + 7;
		int y = lineY(c, margin, MARK, UiText.TITLE);
		UiText.draw(c, "SNOWBALL", UiText.TITLE, x, y, scaleAlpha(theme.text(), a));
		UiText.draw(c, "CLIENT", UiText.TITLE, x + UiText.width(c, "SNOWBALL ", UiText.TITLE), y, scaleAlpha(theme.accent(), a));
	}

	/** A snowball centred at x, y: the light on it stays where it is while its marks turn. */
	private void drawBall(Canvas c, UiTexture ball, UiTexture dents, float x, float y, float angle, float a) {
		c.push();
		c.translate(x, y);
		c.scale((float) (1 / density), (float) (1 / density));
		drawWhole(c, ball, -ball.width() / 2f, -ball.height() / 2f, white(a));
		c.rotate(angle);
		drawWhole(c, dents, -dents.width() / 2f, -dents.height() / 2f, white(a));
		c.pop();
	}

	private void drawList(Canvas c, float dt) {
		Item pointed = null;
		for (int i = 0; i < list.size(); i++) {
			Item item = list.get(i);
			if (item.hovered || (item.focused && pointed == null)) pointed = item;
		}
		if (pointed != null) marked = pointed;
		rollTo.setTarget(marked.y + marked.h / 2f);
		if (theme.motion() <= 0f) rollTo.snap(rollTo.target());
		float at = rollTo.update(dt * theme.motion());
		if (!Float.isNaN(rollerAt)) rolled += at - rollerAt;
		rollerAt = at;

		for (int i = 0; i < list.size(); i++) {
			Item item = list.get(i);
			float t = appear(item.order);
			if (t <= 0f) continue;
			float k = 1f - t;
			c.push();
			c.translate(-k * k * k * 14f, 0f);
			drawRow(c, item, alpha * t);
			c.pop();
		}
		drawBall(c, TitleArt.roller, TitleArt.rollerDents, margin + ROLLER / 2f, at, rolled / (ROLLER / 2f), alpha * appear(1));
	}

	private void drawRow(Canvas c, Item item, float a) {
		UiText.Kind kind = item.kind == Kind.PRIMARY ? UiText.DISPLAY : UiText.UI;
		int quiet = item.tone == theme.accent() ? item.tone : Theme.lerpColor(theme.mutedText(), theme.text(), item.kind == Kind.PRIMARY ? 0.9f : 0.7f);
		int bright = item.tone == RED ? RED : 0xFFFFFFFF;
		int colour = item.blocked != null ? theme.mutedText() : Theme.lerpColor(quiet, bright, item.hover.get());
		if (item.focused) focusRing(c, item, 5, a);
		int x = item.x + GUTTER;
		UiText.draw(c, item.label, kind, x, lineY(c, item.y, item.h, kind), scaleAlpha(colour, a));
		if (item != realms || item.blocked != null) return;
		String news = actions.realmsNews();
		if (news != null) UiText.draw(c, news, UiText.DETAIL, x + UiText.width(c, item.label, kind) + 7, lineY(c, item.y, item.h, UiText.DETAIL), scaleAlpha(theme.accent(), a));
	}

	private void drawServers(Canvas c) {
		if (cardTitle == null) return;
		float t = appear(8);
		float a = alpha * t;
		if (a <= 0f) return;
		if (theme.glass() && c.drawsGlass(theme.menuGlassQuality())) {
			c.glass(new GlassPanel(cardX, cardY, CARD_W, cardH, 8, Theme.NIGHT, Math.max(theme.glassLevel(), MaterialLevel.THICK), theme.menuGlassQuality(), a, true, false));
		} else {
			shape(c, cardX, cardY, CARD_W, cardH, 8, Theme.withAlpha(Theme.NIGHT, 0.86f * a), white(0.10f * a));
		}
		UiText.draw(c, cardTitle, UiText.DETAIL, cardX + 12, lineY(c, cardY + 2, CARD_HEAD - 2, UiText.DETAIL), scaleAlpha(theme.accent(), a));
		int nameH = Math.round(UiText.lineHeight(c, UiText.UI_SMALL));
		int detailH = Math.round(UiText.lineHeight(c, UiText.DETAIL));
		for (int i = 0; i < items.size(); i++) {
			Item item = items.get(i);
			if (item.kind != Kind.SERVER) continue;
			float hover = item.hover.get();
			if (hover > 0.01f) shape(c, item.x, item.y, item.w, item.h, 5, white(0.10f * hover * a), 0);
			if (item.focused) focusRing(c, item, 5, a);
			int name = scaleAlpha(item.blocked != null ? theme.mutedText() : theme.text(), a);
			int x = item.x + 8;
			if (item.detail == null) {
				UiText.draw(c, item.shown, UiText.UI_SMALL, x, lineY(c, item.y, item.h, UiText.UI_SMALL), name);
				continue;
			}
			int y = item.y + (item.h - nameH - detailH - 1) / 2 + 1;
			UiText.draw(c, item.shown, UiText.UI_SMALL, x, y, name);
			UiText.draw(c, item.shownDetail, UiText.DETAIL, x, y + nameH + 1, scaleAlpha(Theme.lerpColor(theme.mutedText(), theme.text(), 0.35f), a));
		}
	}

	private void drawPlate(Canvas c, TitleActions.SkinState skin) {
		float a = shown(plate);
		if (a <= 0f) return;
		float hover = plate.hover.get();
		pill(c, plate, hover, a);
		UiText.draw(c, plate.shown, UiText.UI_SMALL, plate.x + 8, lineY(c, plate.y, plate.h, UiText.UI_SMALL), scaleAlpha(theme.text(), a));
		float iconX = plate.x + plate.w - 16;
		if (skin == TitleActions.SkinState.LOADING) {
			// Three dots taking turns while the skin is on its way.
			for (int i = 0; i < 3; i++) {
				float on = 0.35f + 0.65f * Math.max(0f, (float) Math.sin(time * 5f - i * 0.9f));
				shape(c, Math.round(iconX) + i * 3, plate.y + plate.h / 2 - 1, 2, 2, 1, Theme.withAlpha(theme.accent(), on * a), 0);
			}
		} else {
			Icons.draw(c, LineIcon.EDIT, iconX, plate.y + (plate.h - 8) / 2f, 8, scaleAlpha(Theme.lerpColor(theme.mutedText(), theme.accent(), hover), a));
		}
	}

	private void drawIconButton(Canvas c, Item item, float a) {
		if (a <= 0f) return;
		float hover = item.hover.get();
		pill(c, item, hover, a);
		float size = item.h * 0.55f;
		int colour = item == retry ? RED : Theme.lerpColor(Theme.lerpColor(theme.mutedText(), theme.text(), 0.6f), 0xFFFFFFFF, hover);
		Icons.draw(c, item.icon, item.x + (item.w - size) / 2f, item.y + (item.h - size) / 2f, size, scaleAlpha(colour, a));
		if (item == friends && actions.friendRequests() > 0) shape(c, item.x + item.w - 6, item.y - 1, 6, 6, 3, scaleAlpha(theme.accent(), a), 0);
	}

	/** The dark rounded face of the name plate and the small buttons; nearly solid, so it reads on snow too. */
	private void pill(Canvas c, Item item, float hover, float a) {
		int radius = item.kind == Kind.PLATE ? item.h / 2 : 6;
		int fill = Theme.lerpColor(Theme.NIGHT, Theme.lerpColor(Theme.NIGHT, theme.accent(), 0.30f), hover);
		shape(c, item.x, item.y, item.w, item.h, radius, Theme.withAlpha(fill, 0.80f * a), white((0.12f + 0.16f * hover) * a));
		if (item.focused) focusRing(c, item, radius, a);
	}

	private void focusRing(Canvas c, Item item, int radius, float a) {
		shape(c, item.x - 2, item.y - 2, item.w + 4, item.h + 4, radius + 2, 0, scaleAlpha(theme.accent(), a));
	}

	private void drawFooter(Canvas c) {
		int colour = Theme.lerpColor(theme.mutedText(), theme.text(), 0.35f);
		int y = height - 6 - Math.round(UiText.lineHeight(c, UiText.DETAIL));
		UiText.draw(c, version, UiText.DETAIL, margin, y, scaleAlpha(colour, alpha));
		if (disclaimerX >= 0) UiText.draw(c, DISCLAIMER, UiText.DETAIL, disclaimerX, y, scaleAlpha(colour, alpha));
		if (credits == null) return;
		if (credits.focused) focusRing(c, credits, 3, alpha);
		UiText.draw(c, credits.shown, UiText.DETAIL, credits.x, y, scaleAlpha(Theme.lerpColor(colour, 0xFFFFFFFF, credits.hover.get()), alpha));
	}

	/** A rounded rectangle with smooth edges where the canvas allows it, Minecraft's shapes otherwise. */
	private static void shape(Canvas c, int x, int y, int w, int h, int radius, int fill, int border) {
		if (SmoothShapes.usable(c)) {
			SmoothShapes.roundRect(c, UiText.density(), x, y, w, h, radius, fill, border);
			return;
		}
		GuiDraw.roundedRect(c, x, y, w, h, radius, fill);
		if ((border >>> 24) != 0) GuiDraw.roundedOutline(c, x, y, w, h, radius, border);
	}

	private void drawTooltip(Canvas c, Item item) {
		String text = item.blocked != null ? item.blocked : item.tooltip;
		if (text == null) return;
		int w = UiText.width(c, text, UiText.UI_SMALL) + 14;
		int h = 18;
		int x = Math.max(4, Math.min(width - w - 4, item.x + item.w / 2 - w / 2));
		int y = item.y > height / 2 ? item.y - h - 6 : item.y + item.h + 6;
		shape(c, x, y, w, h, 5, Theme.withAlpha(Theme.NIGHT, 0.96f * alpha), white(0.16f * alpha));
		UiText.draw(c, text, UiText.UI_SMALL, x + 7, lineY(c, y, h, UiText.UI_SMALL), scaleAlpha(theme.text(), alpha));
	}

	// ---- The mouse ----

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (button != 0) return false;
		for (Item item : items) {
			if (item.kind == Kind.PLAYER || !item.contains(mouseX, mouseY)) continue;
			item.press();
			return true;
		}
		// Anywhere the player can be drawn starts a drag, so there is no need to aim.
		if (!overScene(mouseX)) return false;
		long now = System.nanoTime();
		boolean twice = now - lastClick < DOUBLE_CLICK_NS;
		lastClick = twice ? 0L : now;
		if (twice) {
			table.reset();
			return true;
		}
		pressed = true;
		moved = false;
		pressX = dragX = mouseX;
		pressY = dragY = mouseY;
		table.grab();
		return true;
	}

	private boolean overScene(double mouseX) {
		return mouseX >= scene.x && mouseX < scene.x + scene.width;
	}

	@Override
	public boolean mouseDragged(double mouseX, double mouseY, int button) {
		if (!pressed) return false;
		table.drag(mouseX - dragX, mouseY - dragY);
		dragX = mouseX;
		dragY = mouseY;
		if (Math.abs(mouseX - pressX) + Math.abs(mouseY - pressY) > 3) moved = true;
		return true;
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		if (!pressed || button != 0) return false;
		pressed = false;
		table.letGo();
		// A click on the player that was not a drag: they wave.
		if (!moved && player.contains(mouseX, mouseY)) wave();
		return true;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
		if (!overScene(mouseX)) return false;
		table.zoomBy(amount);
		return true;
	}

	@Override
	public void onClose() {
		// The main menu is where the game starts; Escape does nothing here, like the vanilla title screen.
	}

	@Override
	public void removed() {
		pressed = false;
		table.letGo();
		clock.reset();
		client.saveIfDirty();
	}
}
