package app.smarttube.desktop;

import com.liskovsoft.mediaserviceinterfaces.oauth.Account;

final class SettingsMenu {
    static final int[] HEIGHTS = {4320, 2160, 1440, 1080, 720, 480, 360};

    private SettingsMenu() {
    }

    static String height(int height) {
        return height == 4320 ? "8K" : height == 2160 ? "4K" : height + "p";
    }

    private static void toggle(String name, boolean def) {
        Settings.set(name, !Settings.is(name, def));
    }

    static void open(App app) {
        MenuScreen menu = new MenuScreen(app, "Settings");
        menu.addValue("Account", () -> {
            Account account = Yt.account();
            return account != null ? account.getName() != null ? account.getName() : "Signed in" : "Sign in";
        }, () -> accounts(app));
        menu.addValue("Best quality", () -> height(Settings.maxHeight()), () -> {
            MenuScreen list = new MenuScreen(app, "Best quality");
            for (int height : HEIGHTS) {
                list.addChecked(height(height), height == Settings.maxHeight(), () -> Settings.set("max_height", height));
            }
            app.open(list);
        });
        menu.addSwitch("HDR videos", Settings::hdr, () -> toggle("hdr", true));
        menu.addSwitch("SponsorBlock", Settings::sponsorBlock, () -> toggle("sponsorblock", true));
        menu.addValue("What SponsorBlock skips", () -> "", () -> categories(app));
        menu.addSwitch("Play the next video", () -> Settings.is("autoplay", true), () -> toggle("autoplay", true));
        menu.addSwitch("Always play with yt-dlp", () -> Settings.is("ytdlp_only", false), () -> toggle("ytdlp_only", false));
        menu.addSwitch("Start in fullscreen", () -> Settings.is("fullscreen", true), () -> app.onKey(Key.FULLSCREEN, null));
        menu.addValue("Check for updates", () -> App.VERSION, () -> Updater.check(app, true));
        menu.addValue("Gamepad", () -> app.gamepad.name != null ? app.gamepad.name : "Not connected", () -> gamepad(app));
        menu.add("Close SmartTube", app::quit);
        app.open(menu);
    }

    static void categories(App app) {
        MenuScreen list = new MenuScreen(app, "What SponsorBlock skips");
        for (int i = 0; i < Settings.SPONSOR_CATEGORIES.length; i++) {
            String category = Settings.SPONSOR_CATEGORIES[i];
            list.addSwitch(Settings.SPONSOR_NAMES[i], () -> Settings.skips(category), () -> Settings.set("sponsorblock." + category, !Settings.skips(category)));
        }
        app.open(list);
    }

    private static void gamepad(App app) {
        MenuScreen list = new MenuScreen(app, "Gamepad buttons");
        String[][] buttons = {{"Left stick or d-pad", "Move, seek"}, {"A", "Select, pause"}, {"B", "Back"}, {"X", "Search"}, {"Y", "Menu"},
                {"LB / RB", "Seek 10 seconds"}, {"LT / RT", "Previous / next video"}, {"Start", "Pause"}, {"Back / View", "Fullscreen"}};
        for (String[] button : buttons) {
            list.addValue(button[0], () -> button[1], () -> {});
        }
        app.open(list);
    }

    private static void changed(App app) {
        app.background(() -> {
            Yt.invalidate();
            app.post(() -> {
                BrowseScreen browse = app.find(BrowseScreen.class);
                if (browse != null) {
                    browse.reload();
                }
            });
        });
    }

    private static void accounts(App app) {
        if (!Yt.isSigned() && (Yt.signIn().getAccounts() == null || Yt.signIn().getAccounts().isEmpty())) {
            app.open(new SignInScreen(app));
            return;
        }

        MenuScreen list = new MenuScreen(app, "Account");
        for (Account account : Yt.signIn().getAccounts()) {
            String name = account.getName() != null ? account.getName() : "Account";
            list.addChecked(account.getEmail() != null ? name + " (" + account.getEmail() + ")" : name, account.isSelected(), () -> {
                Yt.signIn().selectAccount(account);
                changed(app);
            });
        }
        list.add("Add an account", () -> app.open(new SignInScreen(app)));
        list.add("Sign out", () -> {
            Account account = Yt.account();
            if (account != null) {
                Yt.signIn().removeAccount(account);
                changed(app);
            }
        });
        app.open(list);
    }
}
