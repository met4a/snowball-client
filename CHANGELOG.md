# What's new in Snowball Client

Written for the people who play it. Each release says what changed, what got
fixed, and nothing else. Technical notes live in the commit history.

Snowball updates itself: when it starts it checks for a new version, installs
it and restarts into it, waiting if a game is running. You only download an
installer once.

---

## 2.3.0

### What's new
- **More FPS on every version.** Snowball does less work for the same picture.
  Places full of particles ran a quarter to a third faster in our tests. On 26.2
  and 1.21.11 crowds of mobs and a full HUD gain too, and on 1.8.9 so do places
  full of signs. If something looks wrong, each change has its own switch under
  FPS Boost, Advanced, Engine Tweaks.
- **26.2 starts on Vulkan.** Minecraft's newer way of using your graphics card
  was up to 60% faster than OpenGL in our tests. It is still marked
  experimental, and we measured it on one graphics card only.
  - With Iris installed the game stays on OpenGL, because shaders need it. It
    also stays there if your PC can't run Vulkan, or if you picked OpenGL
    yourself.
  - If the game crashes or looks wrong, open Options, Video Settings, Graphics
    API, choose "Prefer OpenGL" and restart. Tell us which graphics card you
    have.
- **A new main menu** on every version, with your own skin in 3D that you can
  turn with the mouse or the keyboard. For Minecraft's own menu, turn off
  "Snowball main menu" under Menu & Accessibility.
- **Fewer stutters on 26.2 and newer.** The launcher now uses the Java settings
  Mojang ships with those versions, when the game has 4 GB of memory or more.

### Changed
- **Performance profiles no longer install Entity Culling**, for licence reasons.
  If a profile put it in your mods folder, the launcher removes it the next time
  you press Play, and Snowball's own Smart Culling does the job. A copy you added
  yourself stays.
- The launcher and the 1.8.9 client now include all their licence texts.

### Fixed
- **The Visual Quality profile starts on 26.2 again.** It installed a Sodium
  that refuses Iris; it now installs the one Iris was made for.

---

## 2.2.0

### What's new
- **A better Spotify card.**
  - It shows the album next to the artist, the time played and the song's
    length, and a small mark for playing or paused.
  - With chat open, previous, play/pause and next are on the card to click.
    They are also at the top of the Spotify settings page in the Snowball menu,
    which works even with the Spotify HUD switched off.
  - When Spotify isn't running, the card says so in one line instead of
    disappearing. Turn off "When Spotify is closed" to hide it as before.
  - When Spotify can't be read, the card says why: PowerShell not working on
    Windows, or macOS needing permission under Privacy & Security, Automation.
- **Lyrics on 1.8.9.** The Lyrics bar is in 1.8.9's Snowball menu too: the
  line being sung, word by word, with the same colour, timing and width
  settings. The words floating in the world and the song's title card stay on
  the newer versions.
- **The launcher looks like Snowball.**
  - A sunset from Snowball's world sits behind it, and its panels are glass,
    like the menus in game. Turn off "Snowball scene" in Settings for a plain
    background; a picture of your own still replaces it.
  - Home is about Play. Enter plays the instance shown, and until you press
    Play the output box only says what it will show.
  - Buttons show a small spinner while they work. Empty lists, the warning,
    success and error colours, and the instance cards all match from page to
    page.
- **"Install optimisation mods"** is in Settings. Turn it on to let performance
  profiles download their mods from Modrinth.
- **Snowball Utils**, on from the start, under QOL. Small fixes for your own
  view, after ideas from the BactroMod mod:
  - **Map while rowing:** a map in your hand stays up while you row a boat.
  - **Shield during Riptide:** a shield in your other hand stays where it is
    during a Riptide spin, instead of spinning across your view.
  - **Steady night vision:** no flicker in its last ten seconds.
  - **Shield height** and **Held item size**, for your own view. They start at
    the game's own height and size.
  - **F3+F4 without operator**, off unless you turn it on: opens the game mode
    switcher on servers that let you change game mode without being an
    operator. The server still decides.

  It leaves out what would show you more than other players see, such as
  clearing the fog of water, lava, blindness or darkness, or the carved pumpkin
  overlay.
- **The Armor HUD can be slots**, down the side or across: each piece in a
  framed slot with its durability bar under it, an outline where a piece is
  missing, and a red !!! by anything nearly broken (below 10% by default). The
  list stays the default. On 1.8.9 an empty slot is an empty frame.

### Fixed
- **No internet no longer stops you playing** when your Microsoft session has
  run out (after about a day). The launcher starts the game anyway as your
  account, and says so: singleplayer and LAN work, servers won't. You stay
  signed in, and the next launch with internet renews the session as usual.
- **The snowball on the loading screen is smooth.** Its edges were steps a few
  pixels tall at large GUI scales.
- **The Spotify card no longer starts under Keystrokes.** For new players it
  starts lower on the left. If yours already sits under Keystrokes, drag it in
  the HUD editor; your saved places don't move by themselves.
- **"INSTANCES" fits in the launcher's sidebar.** The sidebar is a little
  wider, so the longest label no longer runs past its highlight.
- **Play/pause could pause the wrong app on Windows.** It pressed the
  keyboard's media key, which goes to whatever Windows thinks is playing, such
  as a video in your browser. It now goes to Spotify itself. Each press also
  no longer starts a new background process.
- **The Spotify card could stop updating until you restarted the game** if the
  small background reader on Windows stopped. It now starts again by itself.
- **Updating Sodium could stop Minecraft 26.2 from starting with Iris.** The
  Mods page offered Sodium's newest test build (0.9.4-beta.1), which refuses to
  run with the newest Iris for 26.2, so the game stopped with "Incompatible
  mods found". A mod you have as a full release is now only offered full
  releases. Mods already on a test build still get newer test builds.
- **Two mods that refuse each other are named before you play**, instead of
  Minecraft's error window: the launcher says which mod won't run with which,
  and what to do. When both came from a performance profile, Snowball fixes it
  itself by installing the profile again.
- Performance profiles install full releases, and only take a test build when
  a mod has no release for your Minecraft version.
- The Maximum FPS profile now says what it does. On 1.21.11 and 26.2 it is the
  same as FPS Boost, because ModernFix has no build for them.
- **Updating a mod can no longer lose it.** The old version is kept until the
  new one is in place, and put back if anything goes wrong. A mod that comes
  with other mods it needs is installed whole or not at all.
- **A download cut off half way is cleaned up** the next time Snowball starts or
  you press Play, and an update that was cut off is undone.
- **Mods can't be changed while the game is running.** Turning them on or off,
  adding, removing and applying a performance profile now wait for the game to
  close, as installing and updating already did.
- **No internet, or Modrinth busy, is said in plain words** on the Mods and
  Browse pages, instead of "fetch failed".
- **A damaged settings or accounts file is kept** beside the fresh one, instead
  of being overwritten.
- **A broken instance says what is wrong** and offers its folder, so its worlds
  can be kept safe.

---

## 2.1.0

### What's new
- **Lyrics.** The words of the song Spotify is playing, in time with it. A bar
  on your HUD shows the line being sung and lights up each word as it comes,
  and the words float up in the world around you (or high in the sky). When a
  song starts, its title and artist drift in front of you.
- **Custom Sky.** Swap the Overworld sky for a starry night full of coloured
  clouds: Nebula, Galaxy, Aurora, Sunset, Crimson or your own two colours.
  Choose how many stars and clouds, how bright, and whether it slowly turns.
  Distant land fades into the sky's colour. Only your view changes.
- **Hit Colour, now with effects.** Your hits throw a ripple of light, drops of
  colour that splash the ground, stars on critical hits, and a pillar of light
  when a mob you hit dies. The flash is gold by default and can glow in the
  dark. Each effect has its own switch.
- **Crystal Glow patterns.** Crystals can shimmer, pulse or cycle through the
  rainbow, with a halo of turning rings and sparkles around them. Still never
  shown through walls.
- **New rank badges.** Every rank has a new glass badge: the Snowball logo on
  dark glass, Plus on ice blue. Names no longer carry a [Tag].
- **A new look for the website**, matching Snowglass.

### Fixed
- The Spotify HUD shows the real album cover on Windows instead of a green
  square, and its progress bar now moves on Windows too.
- Hit Colour's Strength slider worked backwards: higher made the flash weaker.

---

## 2.0.0

### What's new
- **Snowglass: a new look for Snowball's menus and HUD.** Real glass you can
  see the world through, blurred and gently bent at the edges, that darkens
  itself just enough to keep text readable over snow, sky, caves or the Nether.
  - **The Right Shift menu** keeps its wheel and list. Each module is now its
    own pane of glass, with smoother switches, a search box that lights up
    while you type, small status tags (like RESTART), and a selection that
    glides between the FPS Boost presets.
  - **Your HUD** sits on compact dark glass tiles a little in from the screen's
    edges. Keystrokes keys are glass and light up while held. The armour HUD
    shows a green, amber or red bar under each item's durability. Potion
    effects list the time on the right.
  - **The HUD editor** snaps elements to each other with guide lines, resizes
    with the scroll wheel, nudges by 8 with Shift + arrows, and has a toolbar
    (Grid, Snap, Reset all, Done). Undo puts back a whole Reset all at once.
  - **Module settings** have new switches, sliders that show their value while
    you drag, side-by-side choices, dropdowns, and full descriptions when you
    rest the mouse on a setting. They also say when a keybind is already used
    by something else. Tab and the arrow keys work everywhere.
  - **The main menu** buttons are glass too, and notifications are glass cards
    that sit below your clock instead of covering it.
- **New options under Menu & Accessibility:**
  - **Glass quality.** Full; Lite, which only blurs and is lighter on older
    PCs; or Off for solid panels.
  - **Transparency**, from clear to fully tinted. The default is Thick: dark
    and easy to read.
  - **HUD glass.** Auto uses Lite while FPS Boost is on.
  - **Reduce motion.**
  - **Font:** Minecraft's font, or the smooth font.

  Your colours, menu size, 3D Menus and high contrast all carry over. High
  contrast always draws solid panels.

### Fixed
- **Dark text on bright buttons was smudged** by its shadow.
- **Rounded outlines had small gaps** where the corners met the edges.
- **Notifications covered the clock** in the top-right corner.

---

## 1.12.0

### What's new
- **Snowball+ is in the store.** Snowball Client stays free; Snowball+ is an
  optional monthly extra at snowball.krakensmp.xyz/store.html. It adds:
  - **Animated capes.** The Cape Studio now draws up to four frames (1-4, +
    copies the frame you are on, - removes it, Play shows the loop). Other
    Snowball players see them change a quarter of a second each. Staff still
    approve each design first.
  - **Three Snowball+ capes:** Glacier, Comet and Prism. Everyone sees them;
    without Snowball+ they show dimmed with a + in Cosmetics.
  - **Name colour.** Pick one of seven colours under Cosmetics. It colours your
    name on your Snowball nametag and in the launcher's chat.
  - **Four more emotes:** Snowball Throw, Flex, Victory and Float, on the third
    page of the emote wheel (B).
  When Snowball+ ends, all of these come off; an approved cape design is kept
  for if you come back.

### Fixed
- **The player count on Home was wrong.** "Playing right now" counted open
  launcher chats, so it said 0 while people were in game, and "All time" only
  counted people who had opened the chat. Both now count everyone playing with
  Snowball, each account once, and the numbers refresh every 20 seconds instead
  of every minute. All time starts counting from this release.
- **Rank tags in the launcher's chat** only showed after reopening the chat;
  new messages now show them straight away.

---

## 1.11.0

### What's new
- **Anti-Crash.** When a mod (or the game) hits an error while you play,
  Snowball saves and closes your world, writes the usual crash report, and shows
  a screen saying what went wrong, which mod it most likely came from and where
  the report is. Press Rejoin to go straight back into the same world or server
  and keep playing, no restart needed. Before, the whole game just closed.
  It's on by default, under Client in the Snowball menu. It can't stop every
  crash: running out of memory, crashes of Java itself or of your graphics
  driver, and errors while the game is still starting still close the game.
  If errors keep coming (three in two minutes), it steps aside and the game
  closes as usual, so a problem never hides behind it. On Minecraft 1.8.9 it
  covers the game itself; a crash of 1.8.9's built-in singleplayer server
  still closes the game.
- **Nick Hider changes your real nametag.** It used to swap your name in chat
  only. Now it also swaps it above your head in third person (F5), in the Tab
  player list and on the scoreboard sidebar, with your Snowball badge kept.
  Each place can be switched off in its settings. It only changes your own
  screen: everyone else still sees your real name, and nothing is sent to the
  server. Other players are left alone too: someone called "Steve_2" stays
  "Steve_2" when you are "Steve".
- **Discord presence works.** Discord now shows that you're on Snowball:
  browsing in the launcher, starting a game, or playing (the Minecraft version
  and your instance's name). It never shows your account, file paths, IP
  addresses or server addresses. Don't want it? Turn off "Show on Discord" in
  the launcher's Settings. In game, switch on Discord presence (under Misc) to
  show what you're doing instead, such as "In singleplayer", or a public
  server's name if you allow it.
- **Map Art Viewer.** A filled map shows its picture in its slot instead of the
  plain map icon, in your inventory, in chests and on the hotbar, so map art is
  easy to tell apart. On by default, under Storage. (Not on 1.8.9 yet.)
- **Search works in 3D Menus windows.** Click the search box in a window and
  type; Esc or Enter hands the keyboard back to the game.
- **Nick Hider and the in-game Discord presence on Minecraft 1.8.9.** Nick
  Hider works in chat, the Tab list and the sidebar (1.8.9 never shows your own
  nametag, so there is nothing to swap there).

### Fixed
- 3D Menus no longer tilts or moves the Snowball main menu. The "Main menu too"
  option is gone; the main menu always stays still.
- Long cape names on the cosmetics page ("Northern lights") no longer run into
  each other; they wrap onto two lines. The cape studio note gets two lines too.
- Nick Hider no longer changes other players whose names contain yours.
- Switching the game's Discord presence on or off while you play no longer
  leaves you with two presences on Discord, or none, until the game closes.

## 1.10.0

### What's new
- **Skin changer.** A new Skins page in the launcher and a Skins panel in game
  (in the Snowball menu, or click your face on the main menu). Add skins by
  player name, link or file, star your favourites, pick Classic or Slim arms,
  and equip one with a click: it changes your real Minecraft skin, so everyone
  sees it. Other players see it after you rejoin a server; you see it on
  yourself at once. Both share one list, so a skin added in one is in the other.
- **3D Menus as windows.** Turn on 3D Menus and, in a world, Snowball's menus
  open as glass windows standing in front of you instead of covering the game.
  They stay where you put them while you look and walk around. Point with the
  crosshair and click, drag or scroll as usual; grab the bar under a window to
  carry it somewhere else (scroll while holding it to push it away or pull it
  closer), and click the red dot beside the bar to close it. A menu opened from
  a window opens beside it, so you can have several up at once. Click a text box
  to type into it; Esc or Enter when you are done. Prefer the old look? Set the
  style to Lean in 3D Menus.
- **A smoother, rounder main menu.** New layout with your account and quick
  buttons in the top corner, a clean column of big rounded buttons with smooth,
  anti-aliased edges, and a smooth, rounded font. Snowball's other menus keep
  Minecraft's own font; to have the smooth font in them too, turn on Smooth
  text under Menu & Accessibility.

### Fixed
- **Your Snowball cape always shows.** It used to hide whenever you also had a
  Minecraft cape (Minecon, Migrator...) or one from another mod such as an
  OptiFine cape. Now the Snowball cape is worn over them, on your back and your
  elytra. Other Snowball players see it; players without Snowball cannot see
  Snowball capes. Turn off "See others' cosmetics" to see everyone's own capes
  instead.
- **Custom capes show straight after a restart**, not only once you have opened
  the cosmetics screen.
- A player who stops using Snowball gets their own cape back at once.

## 1.9.0

### What's new
- **Liquid glass.** Menus, panels and the HUD can be liquid glass (light runs
  along the edges), frosted glass, or the classic flat look, under Menu &
  Accessibility.
- **3D Menus.** Snowball's menus lean towards the mouse, with layers that float
  apart and glass edges you can see the thickness of. Tilt, depth, motion and
  shadows are all adjustable, and it can be turned off.
- **Cleaner menus.** Every icon is now a clean line icon, sharp at any GUI
  scale. The wheel turns into place as it opens, its labels pop in one by one,
  the selection sweeps round to a new category, rows slide in, and a highlight
  glides to whatever you point at. Animation speed 0 still turns all of it off.
- **Spotify.** A HUD card shows the song Spotify is playing, with its cover. No
  sign-in needed. Play/pause, next and previous can be bound to keys.
- **Smart Culling.** Entities and block entities that walls hide completely are
  no longer drawn, which raises FPS in busy places. On by default, on every
  version including 1.8.9. Boost can also uncap your frame rate.
- **Emotes.** Press B for the emote wheel: sixteen emotes, eight a page, each
  shown as a little you striking the pose, in your own skin. Other Snowball
  players see your emotes.
- **Cosmetics.** Eight capes to wear, which other Snowball players see.
  Snowball+ players can paint their own cape pixel by pixel in the Cape Studio;
  it shows once staff approve it.
- **Crystal Glow.** End crystals in a colour of your choice, glowing in the
  dark.
- **New rank badges.** Tester, Bug Hunter and Partner wear the flying snowball
  like Staff, in their own colour; Bug Hunter's old logo is gone.

Emotes, capes, Crystal Glow and badges above other players need Minecraft
1.21.11 or newer; the rest works on 1.8.9 too.

### Fixed
- **Other players' badges show up.** Badges arrive the moment a Snowball player
  comes into view or joins, and a rank change shows straight away. If others
  cannot see your badge, a notification says why.
- **The admin panel tells the truth.** Every action shows the server's answer
  where you clicked ("Alex is now Bug Hunter", or why not) instead of saying
  done before the server had done it, while refusals turned up in chat. An
  unknown rank no longer quietly removes someone's rank, muting works with any
  Minecraft name, and the Ranks tab lists everyone holding a rank and explains
  what each rank can do.

## 1.8.2

### Fixed
- **Snowball updates itself again.** Since 1.7.0 the launcher would only
  install an update signed with Snowball's code-signing certificate, which
  Snowball does not have yet, so every update was downloaded and then refused
  with "not signed by the application owner". It now asks for a signature only
  once your copy is signed itself. Until then, an update is checked against
  the checksum published with the release, as before. **On 1.7.0, 1.8.0 or
  1.8.1, download 1.8.2 from the website and install it once**; your
  instances, mods and worlds stay where they are, and from then on Snowball
  updates itself.
- When an update cannot be installed, Snowball says why and offers the
  download page, instead of "Something unexpected went wrong".

## 1.8.1

### Fixed
- Pressing Play could sit on "Downloading game assets" for around two minutes
  before Minecraft started, though nothing was being downloaded. For each of
  the 4,600 or so game files it checked, the launcher redrew the whole page,
  and every redraw counted your mods again by reading each mod file, which
  kept it too busy to get on with the launch. On our test machine those checks
  now take under half a second instead of 111 seconds.
- The launch card says "Checking game assets" while it checks, and only says
  "Downloading" when something is actually being downloaded.
- Cancel could miss your click during a launch: the button was being replaced
  several times a second.
- The Mods count on Home showed "..." for the whole launch.
- Chat could stay on "Connecting..." until a launch had finished, and said
  "0 online" for a moment after you joined.
- The launch log in Output listed some steps twice.

## 1.8.0

### What's new
- **Nether Travel.** A calculator in the QOL category: type a position and see
  where a portal comes out on the other side. X and Z are divided or multiplied
  by 8, Y stays the same, and negative and decimal numbers work. It starts from
  where you stand, Tab moves between the boxes, Enter copies the block
  position for /tp. The Coordinates HUD can also show the other dimension's
  position under "Show the other dimension".
- **Low Fire, reworked.** The burning overlay is now squashed towards the
  bottom of the screen instead of slid off it, so the flames keep their whole
  shape and no longer blink as the fire animates. Choose the flame height and
  how see-through they are. It measures the same at every resolution and GUI
  scale, and it now works on Minecraft 1.8.9 too. Your old setting carries over.
- **Bring your setup from other launchers.** Import now finds Lunar Client
  (your Fabric mods for each version, options, keybinds and servers, with worlds
  and packs from its game folder), Feather Client, and the Modrinth App again:
  newer Modrinth versions keep their profiles in a database, and Snowball could
  not see any of them. Your .minecraft folder is offered for Badlion and
  LabyMod players, and you pick the version. For anything else, choose a folder.
  With a long list you can search it, and what to bring across is picked first.
- **A Snowball badge now means someone is playing with Snowball Client.**
  Badges used to follow anyone who had ever used Snowball, even while they
  played on another client. Now your game tells Snowball's server every couple
  of minutes that it is running Snowball Client, proved with the key Mojang
  issued to your account (your access token only ever goes to Mojang), and a
  badge only shows while that is true. It goes a few minutes after the game
  closes. Hide yours under Menu & Accessibility, "Show others I use Snowball".
  Players still on 1.7.0 show no badge until their launcher updates them.
- **Snowball's staff get a pixel-art snowball comet** instead of an [Owner],
  [Admin] or [Staff] tag, drawn to fit Minecraft's own pixels in the player
  list and above heads at every GUI scale.
- **Play tells you what it is doing.** The button shows Preparing, Launching
  and Running, with Cancel and Stop, and one instance can only be started once.
  The progress card lists each step: game files, mods, account, starting
  Minecraft, the game window.
- **The launcher gets out of the way.** It minimises when Minecraft opens (or
  closes, if you prefer, and comes back if the game crashes). Everything keeps
  going while it is minimised or in the background.
- **When a launch fails, it says why in plain words** and offers a fix where
  there is one - download Java, use a safe amount of memory, sign in again,
  verify files - with the technical details one click away.
- **Faster to start playing.** Your Minecraft session is kept (encrypted)
  between launches until it runs out, Java installations are remembered,
  natives are only unpacked when they change, and the preparation steps run
  side by side. Preparing an instance went from about 0.75 s to about 0.26 s
  on a warm start on our test machine.
- **A first Mac build (beta)** for Apple Silicon and Intel. It is not signed
  with an Apple certificate yet, so macOS asks before opening it the first
  time, and it tells you about new versions instead of updating itself. On
  GitHub's Mac machines it starts Minecraft 1.21.11 with Snowball Client on
  both chips and 26.2 on Apple Silicon; 1.8.9 is untested on a real Mac.
- Discord Rich Presence was rebuilt in the launcher and in game: it
  reconnects when Discord restarts, sends one presence at a time within
  Discord's limits, and never shows IP addresses, home or dynamic-DNS server
  names, your account or your files. Showing a server's name is off unless you
  turn it on, and then only public domains are shown. It needs Snowball's own
  Discord application, which this build does not have yet, so for now it says
  "not set up" instead of pretending to work.

### Fixed
- The game cut to black for a frame when a resource pack or the language
  reloaded while playing. It now fades exactly like Minecraft does.
- The Mojang logo and progress bar showed through Snowball's loading screen as
  it faded, and the loading screen asked for text before Minecraft could draw
  any, which logged shader errors on every start.
- Module names in the wheel could run into the next segment.
- At GUI scale 1, panel titles ran into the line below them.
- Pressing Play twice could start the same instance twice.
- The progress card disappeared right after pressing Play.
- A launcher left open for more than a day could start Minecraft with a
  session that had run out.
- Settings said "Launcher 1.5.1" whatever the version was.
- The "Install optimisation mods" switch did not save.
- The rank badge in the player list was blurry.
- Scrollbars were the system's white ones on a dark window.

## 1.7.0

### What's new
- **Pick your own menu colours in game.** Open the Snowball menu, then Client,
  then Menu & Accessibility: Menu colour and Panel colour open a colour picker
  with swatches, hue, saturation and brightness, and a box for a hex code. The
  menus change as you drag. The same picker now opens for every colour setting,
  like the crosshair and hit colour.
- **The mod check knows the mods everyone uses.** Mods downloaded from Modrinth
  are recognised by their fingerprint and set aside as known, so Fabric API,
  Sodium, Flashback and the rest no longer show up as something to worry about.
  Only files it cannot vouch for are read, and a file pretending to be a popular
  mod is still caught because its fingerprint does not match. Only the
  fingerprint is sent to Modrinth, never the file.
- The mod check is friendlier to read: no more red and yellow warnings, plain
  words for what it found, and details that open when you ask for them.
- Your Snowball badge shows above your head in game, not only in the player
  list. Press F5 to see yours, and you will see other Snowball players' badges
  above theirs.
- The admin panel is rebuilt. Proper tabs, each field sits next to its buttons,
  and on a wide screen the sections sit side by side instead of stretching
  across the whole window.
- The launcher front page is rebuilt: one large panel for your instance and the
  Play button, and a column for your version, who is online and quick actions.
  No news feed and no adverts.
- Make the launcher yours: any accent colour, a picture of your own behind it,
  and a compact layout for small screens.
- Everything fits every screen, from a 1280x720 laptop at 150% scaling to a
  1440p monitor.
- Smooth, short animations throughout, all switched off by Reduce motion.
- Descriptions in the in-game menu are easier to read on smaller screens.

### Fixed
- Importing from the official Minecraft Launcher could give an instance
  Fabric's version number instead of Minecraft's (0.19.5 instead of 1.21.11),
  and that instance could never start. New imports read it correctly, and
  instances already imported this way are repaired when the launcher starts.
- Long instance names ran across the card next to them.
- Download and update progress bars never moved. Neither did several other
  small layout details, which were being blocked by the launcher's own
  security settings; they now show as intended, and the security settings
  are unchanged.
- The mod check's details could not be closed, and were open from the start.
- The admin panel's People list, bug reports and player lookups loaded but never
  appeared.
- Buttons at the top of the Mods and Browse pages ran off the side of a small
  window.
- The message about which Minecraft versions Snowball Client supports named
  Fabric where it meant Minecraft.

---

## 1.6.3

### Fixed
- Snowball could not check for updates at all. Every installed copy failed the
  moment it looked, with an error about `autoDownload`, which means automatic
  updating has never actually run for anyone - it only ever worked while the
  launcher was being developed. This is the last version you have to install by
  hand.

---

## 1.6.2

### What's new
- Snowball updates itself when it starts. There is nothing to click and no
  installer to run: if a new version is out, it is installed and Snowball
  restarts into it before you get going. It waits if a game is running.
- A new application icon, so Snowball is easier to pick out on the taskbar.

---

## 1.6.1

### Fixed
- Minecraft crashed on startup with 1.6.0 on Minecraft 1.21.11: the Snowball
  client mod failed to load, so the game stopped about twelve seconds in. The
  glass-menu code was looking for a method under its 26.2 name on a version that
  calls it something else.
- The Mods page showed the client as 1.5.1 while the launcher said 1.6.0. They
  are the same number again.
- Every chat message appeared twice. Joining chat while a reconnect was already
  on its way opened a second connection, and both delivered everything.
- The announcement banner only appeared once you had joined chat. It now shows
  wherever you are in the launcher, without joining.
- The admin panel showed tabs to Staff and Developer but refused every button on
  them. It now allows exactly what your rank allows.
- Rank history never loaded in the admin panel.

---

## 1.6.0

### What's new
- The launcher has been redesigned. Text is sharp at every Windows scaling
  level, the layout holds together from 720p up to 1440p, and the interface is
  quieter — no glow, no oversized cards, the same look on every page.
- Home now tells you what you need at a glance: your instance and Play on the
  left, and on the right the version you are on, whether an update is waiting,
  how many people are on Snowball, and the four things you usually click.
- Updates show their progress properly: downloading, checking, then ready, with
  a real percentage and the size.
- When something goes wrong, Snowball says what happened in plain words and what
  to try, with **Copy details** and **Open logs** for when you need the rest.
- Settings has log controls: open the folder, copy the recent log, and choose
  how long logs are kept.
- Rank badges are redrawn. Every Snowball player now wears the snowball in the
  player list, with their rank's emblem set into it — a flask for Tester, a
  beetle for Bug Hunter, a star for Partner, a shield for Staff, brackets for
  Developer, a crown for Owner. The same badge appears in chat and in the
  launcher, so a rank looks the same everywhere.

### Fixed
- The launcher looked pixelated. It was the interface font and the way the logo
  was scaled; both are fixed.
- On a 1080p screen at 200% scaling the window was larger than the screen and
  could not be placed properly.
- Three parts of the interface had no styling at all and rendered as bare text:
  the output panel header, rank badges, and rows in the mod checker.
- Rank badges looked blurry in the player list. They were drawn at a size that
  did not divide evenly into the size they were stored at.
- An update that failed to apply used to leave no trace. Snowball now notices on
  the next start and offers to try again.
- A download that arrives damaged or is not actually a newer version is refused
  instead of installed.

---

## 1.5.1

### What's new
- The launcher shows its own version, under the logo and in Settings.

### Fixed
- Global chat would not connect. Snowball now proves which account you are
  without needing to reach Mojang's servers from the chat backend, which is what
  was failing.

---

## 1.5.0

### What's new
- Eight ranks, from Snowball through to Owner, shown in chat and in the TAB list.
- A HUD editor: drag, resize, rotate and align every module, with snapping,
  undo and saved layouts.
- Ten module categories in the in-game menu, with a radial menu that fits them.
- Performance presets, from Potato to Competitive.
- Glass menus: see the world through the in-game interface.
- A player counter, so you can see how many people are on Snowball.
- Owner tools: ranks, people, bug reports and feature switches.

---

## 1.4.0

### What's new
- The launcher updates itself. After this version you no longer download an
  installer for each release.
- Import your instances from other launchers.
- Mods are checked for known malware patterns before they run, on your machine.

---

## 1.3.0 and earlier

Instance management, Fabric / Quilt / Forge / NeoForge support, automatic Java
downloads, the Modrinth mod browser, Microsoft sign-in, and the first releases
of the Snowball client itself.
