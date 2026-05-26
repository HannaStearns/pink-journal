import javax.swing.*;
import javax.swing.border.*;
import javax.swing.event.*;
import javax.swing.table.DefaultTableModel;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.print.PrinterException;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;

import java.time.*;
import java.time.format.DateTimeFormatter;

import java.util.*;
import java.util.List;

public class Journal extends JFrame {

    // MAIN APP FOLDERS
    private final Path appFolder = Paths.get(System.getProperty("user.home"), "BloomingJournalData");
    private final Path accountsFile = appFolder.resolve("accounts.properties");

    // CURRENT USER FOLDERS
    private String currentUser = "";
    private Path userFolder;
    private Path entriesFolder;
    private Path autosaveFile;
    private Path moodLogFile;
    private Path settingsFile;

    // APP STATE
    private boolean darkMode = false;
    private boolean musicPlaying = false;
    private String currentEntryFileName = null;

    // COLORS
    private Color lightPink = new Color(255, 241, 247);
    private Color palePink = new Color(255, 249, 252);
    private Color hotPink = new Color(244, 91, 152);
    private Color softPink = new Color(255, 218, 232);
    private Color textPink = new Color(150, 35, 88);
    private Color borderPink = new Color(245, 166, 196);
    private Color ink = new Color(45, 30, 45);

    // LAYOUT
    private CardLayout cardLayout;
    private JPanel pages;
    private BloomBackground background;
    private JPanel sidebar;

    // JOURNAL
    private JTextArea journalText;
    private JLabel wordCountLabel;
    private JLabel autosaveLabel;
    private JLabel clockLabel;

    private JComboBox<String> moodBox;
    private JComboBox<String> weatherBox;
    private JComboBox<String> fontBox;
    private JComboBox<String> sizeBox;

    // GALLERY
    private DefaultTableModel galleryModel;
    private JTable galleryTable;
    private JTextArea galleryPreview;

    // ANALYTICS
    private DefaultTableModel analyticsModel;
    private JTable analyticsTable;

    // MOOD
    private JComboBox<String> moodPageBox;
    private JTextArea moodNotes;

    // STATS
    private JLabel statEntries;
    private JLabel statWords;
    private JLabel statDays;
    private JLabel statStreak;
    private JLabel statMoodCounts;

    // MUSIC
    private JLabel musicLabel;
    private JSlider musicSlider;

    public Journal() {
        prepareAppFolder();
        showAccountScreen();
        prepareUserFolder();
        loadSettings();

        buildApp();

        loadAutosave();
        refreshStats();
        refreshGallery();
        refreshAnalytics();

        startClock();
        startAutosave();

        setVisible(true);
    }

    // ======================================================
    // ACCOUNT SYSTEM
    // ======================================================

    private void prepareAppFolder() {
        try {
            Files.createDirectories(appFolder);

            if (!Files.exists(accountsFile)) {
                Files.createFile(accountsFile);
            }

        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Could not create the app folder.");
            System.exit(0);
        }
    }

    private void showAccountScreen() {
        while (true) {
            String[] options = {"Log In", "Sign Up", "Exit"};

            int choice = JOptionPane.showOptionDialog(
                    null,
                    "Welcome to My Blooming Journal 🌸\n\nChoose an option:",
                    "Blooming Journal Account",
                    JOptionPane.DEFAULT_OPTION,
                    JOptionPane.PLAIN_MESSAGE,
                    null,
                    options,
                    options[0]
            );

            if (choice == 0) {
                if (login()) return;
            } else if (choice == 1) {
                if (signUp()) return;
            } else {
                System.exit(0);
            }
        }
    }

    private boolean login() {
        JTextField usernameField = new JTextField();
        JPasswordField passwordField = new JPasswordField();

        JPanel form = new JPanel(new GridLayout(4, 1, 6, 6));
        form.add(new JLabel("Username:"));
        form.add(usernameField);
        form.add(new JLabel("Password:"));
        form.add(passwordField);

        int result = JOptionPane.showConfirmDialog(
                null,
                form,
                "Log In",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE
        );

        if (result != JOptionPane.OK_OPTION) return false;

        String username = cleanUsername(usernameField.getText());
        String password = new String(passwordField.getPassword());

        if (username.isEmpty() || password.isEmpty()) {
            JOptionPane.showMessageDialog(null, "Username and password cannot be blank.");
            return false;
        }

        Properties accounts = loadAccounts();

        if (!accounts.containsKey(username)) {
            JOptionPane.showMessageDialog(null, "That username does not exist. Try signing up.");
            return false;
        }

        String savedHash = accounts.getProperty(username);
        String typedHash = hashPassword(password);

        if (!savedHash.equals(typedHash)) {
            JOptionPane.showMessageDialog(null, "Wrong password.");
            return false;
        }

        currentUser = username;
        return true;
    }

    private boolean signUp() {
        JTextField usernameField = new JTextField();
        JPasswordField passwordField = new JPasswordField();
        JPasswordField confirmField = new JPasswordField();

        JPanel form = new JPanel(new GridLayout(6, 1, 6, 6));
        form.add(new JLabel("Create username:"));
        form.add(usernameField);
        form.add(new JLabel("Create password:"));
        form.add(passwordField);
        form.add(new JLabel("Confirm password:"));
        form.add(confirmField);

        int result = JOptionPane.showConfirmDialog(
                null,
                form,
                "Sign Up",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE
        );

        if (result != JOptionPane.OK_OPTION) return false;

        String username = cleanUsername(usernameField.getText());
        String password = new String(passwordField.getPassword());
        String confirm = new String(confirmField.getPassword());

        if (!username.matches("[a-zA-Z0-9_]{3,20}")) {
            JOptionPane.showMessageDialog(
                    null,
                    "Username must be 3-20 characters.\nUse letters, numbers, or underscores only."
            );
            return false;
        }

        if (password.isEmpty()) {
            JOptionPane.showMessageDialog(null, "Password cannot be blank.");
            return false;
        }

        if (!password.equals(confirm)) {
            JOptionPane.showMessageDialog(null, "Passwords do not match.");
            return false;
        }

        Properties accounts = loadAccounts();

        if (accounts.containsKey(username)) {
            JOptionPane.showMessageDialog(null, "That username is already taken. Pick another one.");
            return false;
        }

        accounts.setProperty(username, hashPassword(password));
        saveAccounts(accounts);

        currentUser = username;

        JOptionPane.showMessageDialog(null, "Account created 🌸\nLogged in as: " + currentUser);
        return true;
    }

    private String cleanUsername(String username) {
        if (username == null) return "";
        return username.trim().toLowerCase();
    }

    private Properties loadAccounts() {
        Properties accounts = new Properties();

        try (InputStream in = Files.newInputStream(accountsFile)) {
            accounts.load(in);
        } catch (Exception ignored) {}

        return accounts;
    }

    private void saveAccounts(Properties accounts) {
        try (OutputStream out = Files.newOutputStream(accountsFile)) {
            accounts.store(out, "Blooming Journal Accounts");
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Could not save account.");
        }
    }

    private String hashPassword(String password) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(password.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();

            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }

            return sb.toString();

        } catch (Exception e) {
            return password;
        }
    }

    private void prepareUserFolder() {
        try {
            userFolder = appFolder.resolve("users").resolve(currentUser);
            entriesFolder = userFolder.resolve("entries");
            autosaveFile = userFolder.resolve("autosave.txt");
            moodLogFile = userFolder.resolve("mood_log.csv");
            settingsFile = userFolder.resolve("settings.properties");

            Files.createDirectories(entriesFolder);

        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Could not create user folder.");
            System.exit(0);
        }
    }

    // ======================================================
    // SETTINGS
    // ======================================================

    private void loadSettings() {
        if (!Files.exists(settingsFile)) return;

        Properties p = new Properties();

        try (InputStream in = Files.newInputStream(settingsFile)) {
            p.load(in);
            darkMode = Boolean.parseBoolean(p.getProperty("darkMode", "false"));
        } catch (Exception ignored) {}
    }

    private void saveSettings() {
        Properties p = new Properties();
        p.setProperty("darkMode", String.valueOf(darkMode));

        try (OutputStream out = Files.newOutputStream(settingsFile)) {
            p.store(out, "Blooming Journal Settings");
        } catch (Exception ignored) {}
    }

    // ======================================================
    // BUILD APP
    // ======================================================

    private void buildApp() {
        setTitle("🌸 My Blooming Journal - " + currentUser + " 🌸");
        setSize(1320, 790);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        background = new BloomBackground();
        background.setLayout(new BorderLayout(12, 12));
        background.setBorder(new EmptyBorder(12, 12, 12, 12));

        setContentPane(background);

        background.add(createHeader(), BorderLayout.NORTH);
        background.add(createSidebar(), BorderLayout.WEST);
        background.add(createPages(), BorderLayout.CENTER);
        background.add(createRightPanel(), BorderLayout.EAST);
        background.add(createFooter(), BorderLayout.SOUTH);

        applyTheme();
    }

    private JPanel createHeader() {
        RoundPanel header = new RoundPanel(new Color(255, 226, 237), 30);
        header.setLayout(new BorderLayout(10, 10));
        header.setBorder(new EmptyBorder(10, 20, 10, 20));

        FlowerHeader flowers = new FlowerHeader();
        flowers.setPreferredSize(new Dimension(190, 80));

        JPanel titles = new JPanel(new GridLayout(2, 1));
        titles.setOpaque(false);

        JLabel title = new JLabel("My Blooming Journal", SwingConstants.CENTER);
        title.setFont(new Font("Serif", Font.BOLD, 50));
        title.setForeground(textPink);

        JLabel subtitle = new JLabel(
                "Logged in as " + currentUser + "  •  Write your heart. Heal your soul. Grow every day. 💗",
                SwingConstants.CENTER
        );
        subtitle.setFont(new Font("Serif", Font.ITALIC, 19));
        subtitle.setForeground(new Color(105, 35, 70));

        titles.add(title);
        titles.add(subtitle);

        RoundPanel clockBox = new RoundPanel(new Color(255, 249, 252), 28);
        clockBox.setLayout(new BorderLayout());
        clockBox.setPreferredSize(new Dimension(245, 78));

        clockLabel = new JLabel("", SwingConstants.CENTER);
        clockLabel.setFont(new Font("SansSerif", Font.BOLD, 18));
        clockLabel.setForeground(ink);

        clockBox.add(clockLabel);

        header.add(flowers, BorderLayout.WEST);
        header.add(titles, BorderLayout.CENTER);
        header.add(clockBox, BorderLayout.EAST);

        return header;
    }

    private JPanel createSidebar() {
        sidebar = new RoundPanel(new Color(255, 239, 246), 26);
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setPreferredSize(new Dimension(235, 0));
        sidebar.setBorder(new EmptyBorder(12, 12, 12, 12));

        JLabel hello = new JLabel(
                "<html><center>🐰<br><b>Hello, " + currentUser + "! 💕</b><br>You’re doing<br>amazing today! ✨</center></html>"
        );
        hello.setFont(new Font("SansSerif", Font.PLAIN, 15));
        hello.setForeground(textPink);
        hello.setAlignmentX(Component.CENTER_ALIGNMENT);

        sidebar.add(hello);
        sidebar.add(Box.createVerticalStrut(12));

        addNav("📖  Journal", "journal");
        addNav("🖼  Gallery", "gallery");
        addNav("📅  Calendar", "calendar");
        addNav("😊  Mood Tracker", "mood");
        addNav("📊  Analytics", "analytics");
        addNav("🌸  Stickers", "stickers");
        addNav("🎨  Themes", "themes");
        addNav("🎵  Music", "music");
        addNav("⚙  Settings", "settings");

        sidebar.add(Box.createVerticalGlue());

        RoundPanel note = new RoundPanel(new Color(255, 249, 222), 14);
        note.setMaximumSize(new Dimension(195, 110));
        note.setLayout(new BorderLayout());

        JLabel noteText = new JLabel(
                "<html><center><b>Daily Affirmation</b><br><br>“You are enough,<br>just as you are.” 🌷</center></html>",
                SwingConstants.CENTER
        );
        noteText.setFont(new Font("Serif", Font.PLAIN, 14));
        noteText.setForeground(textPink);

        note.add(noteText);

        sidebar.add(note);
        sidebar.add(Box.createVerticalStrut(10));

        RoundPanel musicMini = new RoundPanel(new Color(255, 204, 225), 20);
        musicMini.setMaximumSize(new Dimension(210, 82));
        musicMini.setLayout(new BorderLayout());

        JLabel m = new JLabel("<html><b>Now Playing 🎵</b><br>Daydream<br><small>lofi journal mix</small></html>");
        JButton play = cuteButton("▶");

        play.addActionListener(e -> toggleMusic());

        musicMini.add(m, BorderLayout.CENTER);
        musicMini.add(play, BorderLayout.EAST);

        sidebar.add(musicMini);

        return sidebar;
    }

    private void addNav(String text, String pageName) {
        JButton b = navButton(text);

        b.addActionListener(e -> {
            if (pageName.equals("gallery")) refreshGallery();
            if (pageName.equals("analytics")) refreshAnalytics();
            if (pageName.equals("journal")) journalText.requestFocus();

            cardLayout.show(pages, pageName);
        });

        sidebar.add(b);
        sidebar.add(Box.createVerticalStrut(7));
    }

    private JPanel createPages() {
        cardLayout = new CardLayout();

        pages = new JPanel(cardLayout);
        pages.setOpaque(false);

        pages.add(createJournalPage(), "journal");
        pages.add(createGalleryPage(), "gallery");
        pages.add(createCalendarPage(), "calendar");
        pages.add(createMoodPage(), "mood");
        pages.add(createAnalyticsPage(), "analytics");
        pages.add(createStickersPage(), "stickers");
        pages.add(createThemesPage(), "themes");
        pages.add(createMusicPage(), "music");
        pages.add(createSettingsPage(), "settings");

        return pages;
    }

    // ======================================================
    // JOURNAL PAGE
    // ======================================================

    private JPanel createJournalPage() {
        JPanel page = new JPanel(new BorderLayout(10, 10));
        page.setOpaque(false);

        RoundPanel top = new RoundPanel(new Color(255, 246, 250), 22);
        top.setLayout(new FlowLayout(FlowLayout.LEFT, 9, 9));

        JButton newBtn = topButton("📝 New Entry");
        JButton saveBtn = topButton("💾 Save Entry");
        JButton openBtn = topButton("📂 Open Entry");
        JButton galleryBtn = topButton("🖼 Gallery");
        JButton pdfBtn = topButton("📄 Export PDF");
        JButton lockBtn = topButton("🔒 Lock");
        JButton themeBtn = topButton("🎨 Themes");
        JButton musicBtn = topButton("🎵 Music");
        JButton logoutBtn = topButton("🚪 Log Out");

        newBtn.addActionListener(e -> newEntry());
        saveBtn.addActionListener(e -> saveEntry());
        openBtn.addActionListener(e -> openEntryDialog());

        galleryBtn.addActionListener(e -> {
            refreshGallery();
            cardLayout.show(pages, "gallery");
        });

        pdfBtn.addActionListener(e -> exportPDF());
        lockBtn.addActionListener(e -> lockJournal());
        themeBtn.addActionListener(e -> cardLayout.show(pages, "themes"));
        musicBtn.addActionListener(e -> cardLayout.show(pages, "music"));
        logoutBtn.addActionListener(e -> logout());

        top.add(newBtn);
        top.add(saveBtn);
        top.add(openBtn);
        top.add(galleryBtn);
        top.add(pdfBtn);
        top.add(lockBtn);
        top.add(themeBtn);
        top.add(musicBtn);
        top.add(logoutBtn);

        RoundPanel editorBox = new RoundPanel(new Color(255, 249, 252), 26);
        editorBox.setLayout(new BorderLayout(8, 8));
        editorBox.setBorder(new EmptyBorder(14, 14, 14, 14));

        JPanel format = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        format.setOpaque(false);

        fontBox = new JComboBox<>(new String[]{"Serif", "SansSerif", "Monospaced", "Dialog"});
        sizeBox = new JComboBox<>(new String[]{"16", "18", "20", "22", "24", "28", "32"});
        sizeBox.setSelectedItem("22");

        JButton bold = smallButton("B");
        JButton italic = smallButton("I");
        JButton clear = smallButton("Clear");
        JButton sticker = smallButton("😊 Sticker");

        fontBox.addActionListener(e -> updateEditorFont(Font.PLAIN));
        sizeBox.addActionListener(e -> updateEditorFont(Font.PLAIN));
        bold.addActionListener(e -> updateEditorFont(Font.BOLD));
        italic.addActionListener(e -> updateEditorFont(Font.ITALIC));
        clear.addActionListener(e -> journalText.setText(""));
        sticker.addActionListener(e -> stickerPopup());

        format.add(new JLabel("Font:"));
        format.add(fontBox);
        format.add(new JLabel("Size:"));
        format.add(sizeBox);
        format.add(bold);
        format.add(italic);
        format.add(sticker);
        format.add(clear);

        journalText = new JTextArea();
        journalText.setFont(new Font("Serif", Font.PLAIN, 22));
        journalText.setLineWrap(true);
        journalText.setWrapStyleWord(true);
        journalText.setMargin(new Insets(24, 24, 24, 24));
        journalText.setBackground(Color.WHITE);
        journalText.setForeground(ink);
        journalText.setText(todayTitle() + " ✨\n\nDear Journal,\n\n");

        journalText.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) {
                textChanged();
            }

            public void removeUpdate(DocumentEvent e) {
                textChanged();
            }

            public void changedUpdate(DocumentEvent e) {
                textChanged();
            }

            private void textChanged() {
                updateWordCount();

                if (autosaveLabel != null) {
                    autosaveLabel.setText("● Editing...");
                    autosaveLabel.setForeground(new Color(210, 120, 0));
                }
            }
        });

        JScrollPane scroll = new JScrollPane(journalText);
        scroll.setBorder(new LineBorder(borderPink, 1, true));

        RoundPanel bottom = new RoundPanel(new Color(255, 247, 251), 18);
        bottom.setLayout(new FlowLayout(FlowLayout.LEFT, 18, 8));

        wordCountLabel = new JLabel("Words: 0");

        moodBox = new JComboBox<>(new String[]{
                "😊 Happy",
                "😔 Sad",
                "😴 Tired",
                "😡 Angry",
                "😌 Calm",
                "😰 Anxious",
                "🤩 Excited"
        });

        weatherBox = new JComboBox<>(new String[]{
                "☀ Sunny",
                "🌧 Rainy",
                "⛅ Cloudy",
                "❄ Snowy",
                "🌙 Night"
        });

        autosaveLabel = new JLabel("● Autosaved");
        autosaveLabel.setForeground(new Color(30, 150, 55));

        bottom.add(wordCountLabel);
        bottom.add(new JLabel("Mood:"));
        bottom.add(moodBox);
        bottom.add(new JLabel("Weather:"));
        bottom.add(weatherBox);
        bottom.add(autosaveLabel);

        editorBox.add(format, BorderLayout.NORTH);
        editorBox.add(scroll, BorderLayout.CENTER);
        editorBox.add(bottom, BorderLayout.SOUTH);

        FlowerGarden garden = new FlowerGarden();
        garden.setPreferredSize(new Dimension(100, 78));

        page.add(top, BorderLayout.NORTH);
        page.add(editorBox, BorderLayout.CENTER);
        page.add(garden, BorderLayout.SOUTH);

        return page;
    }

    // ======================================================
    // GALLERY PAGE
    // ======================================================

    private JPanel createGalleryPage() {
        RoundPanel page = pageBase("🖼 Former Journals Gallery");

        galleryModel = new DefaultTableModel(new String[]{"Saved Timestamp", "Date", "Words", "File"}, 0) {
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        galleryTable = new JTable(galleryModel);
        galleryTable.setRowHeight(28);
        galleryTable.setFont(new Font("SansSerif", Font.PLAIN, 14));

        galleryPreview = new JTextArea("Click a saved journal to preview it here 🌸");
        galleryPreview.setEditable(false);
        galleryPreview.setFont(new Font("Serif", Font.PLAIN, 18));
        galleryPreview.setLineWrap(true);
        galleryPreview.setWrapStyleWord(true);
        galleryPreview.setMargin(new Insets(16, 16, 16, 16));

        galleryTable.getSelectionModel().addListSelectionListener(e -> previewSelectedEntry());

        JSplitPane split = new JSplitPane(
                JSplitPane.VERTICAL_SPLIT,
                new JScrollPane(galleryTable),
                new JScrollPane(galleryPreview)
        );
        split.setResizeWeight(0.45);

        JPanel buttons = new JPanel(new FlowLayout());
        buttons.setOpaque(false);

        JButton refresh = topButton("Refresh");
        JButton open = topButton("Open Selected");
        JButton delete = topButton("Delete Selected");
        JButton back = topButton("Back to Journal");

        refresh.addActionListener(e -> refreshGallery());
        open.addActionListener(e -> openSelectedGalleryEntry());
        delete.addActionListener(e -> deleteSelectedGalleryEntry());
        back.addActionListener(e -> cardLayout.show(pages, "journal"));

        buttons.add(refresh);
        buttons.add(open);
        buttons.add(delete);
        buttons.add(back);

        page.add(split, BorderLayout.CENTER);
        page.add(buttons, BorderLayout.SOUTH);

        return page;
    }

    // ======================================================
    // CALENDAR PAGE
    // ======================================================

    private JPanel createCalendarPage() {
        RoundPanel page = pageBase("📅 Calendar");

        JTextArea calendar = new JTextArea(makeCalendar());
        calendar.setEditable(false);
        calendar.setFont(new Font("Monospaced", Font.PLAIN, 20));
        calendar.setBackground(Color.WHITE);
        calendar.setForeground(ink);

        JButton createToday = topButton("Create Today’s Entry");

        createToday.addActionListener(e -> {
            newEntry();
            cardLayout.show(pages, "journal");
        });

        page.add(new JScrollPane(calendar), BorderLayout.CENTER);
        page.add(createToday, BorderLayout.SOUTH);

        return page;
    }

    // ======================================================
    // MOOD PAGE
    // ======================================================

    private JPanel createMoodPage() {
        RoundPanel page = pageBase("😊 Mood Tracker");

        JPanel top = new JPanel(new FlowLayout());
        top.setOpaque(false);

        moodPageBox = new JComboBox<>(new String[]{
                "😊 Happy",
                "😔 Sad",
                "😴 Tired",
                "😡 Angry",
                "😌 Calm",
                "😰 Anxious",
                "🤩 Excited"
        });

        JButton saveMood = topButton("Save Mood Log");

        saveMood.addActionListener(e -> saveMoodLog());

        top.add(new JLabel("Today I feel:"));
        top.add(moodPageBox);
        top.add(saveMood);

        moodNotes = new JTextArea("Write why you feel this way today...\n");
        moodNotes.setFont(new Font("Serif", Font.PLAIN, 22));
        moodNotes.setLineWrap(true);
        moodNotes.setWrapStyleWord(true);
        moodNotes.setMargin(new Insets(20, 20, 20, 20));

        page.add(top, BorderLayout.NORTH);
        page.add(new JScrollPane(moodNotes), BorderLayout.CENTER);

        return page;
    }

    // ======================================================
    // ANALYTICS PAGE
    // ======================================================

    private JPanel createAnalyticsPage() {
        RoundPanel page = pageBase("📊 Analytics");

        analyticsModel = new DefaultTableModel(new String[]{"Date", "Saved Timestamp", "File", "Words"}, 0) {
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        analyticsTable = new JTable(analyticsModel);
        analyticsTable.setRowHeight(28);
        analyticsTable.setFont(new Font("SansSerif", Font.PLAIN, 14));

        JTextArea note = new JTextArea(
                "Stats are calculated from your saved entries and mood logs. Each user account has separate private stats."
        );
        note.setEditable(false);
        note.setLineWrap(true);
        note.setWrapStyleWord(true);
        note.setFont(new Font("Serif", Font.PLAIN, 18));

        JButton refresh = topButton("Refresh Accurate Stats");

        refresh.addActionListener(e -> {
            refreshStats();
            refreshAnalytics();
        });

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setOpaque(false);
        bottom.add(note, BorderLayout.CENTER);
        bottom.add(refresh, BorderLayout.SOUTH);

        page.add(new JScrollPane(analyticsTable), BorderLayout.CENTER);
        page.add(bottom, BorderLayout.SOUTH);

        return page;
    }

    // ======================================================
    // STICKERS PAGE
    // ======================================================

    private JPanel createStickersPage() {
        RoundPanel page = pageBase("🌸 Stickers");

        JPanel grid = new JPanel(new GridLayout(4, 6, 10, 10));
        grid.setOpaque(false);

        String[] stickers = {
                "🌸", "💗", "✨", "🎀", "🌷", "⭐",
                "🦋", "☁", "🍓", "🌙", "😊", "💌",
                "🌻", "🧸", "🍰", "🕯", "🌹", "💐",
                "🩷", "🍄", "🪻", "🌼", "☕", "📖"
        };

        for (String s : stickers) {
            JButton b = topButton(s);
            b.setFont(new Font("SansSerif", Font.PLAIN, 30));

            b.addActionListener(e -> {
                insertSticker(((JButton) e.getSource()).getText());
                cardLayout.show(pages, "journal");
            });

            grid.add(b);
        }

        page.add(grid, BorderLayout.CENTER);

        return page;
    }

    // ======================================================
    // THEMES PAGE
    // ======================================================

    private JPanel createThemesPage() {
        RoundPanel page = pageBase("🎨 Themes");

        JPanel grid = new JPanel(new GridLayout(2, 2, 20, 20));
        grid.setOpaque(false);

        JButton pinkTheme = topButton("🌸 Pink Bloom");
        JButton purpleTheme = topButton("💜 Lavender Dream");
        JButton greenTheme = topButton("🌿 Soft Garden");
        JButton darkTheme = topButton("🌙 Night Journal");

        pinkTheme.addActionListener(e -> setTheme(
                false,
                new Color(255, 241, 247),
                new Color(244, 91, 152),
                new Color(150, 35, 88)
        ));

        purpleTheme.addActionListener(e -> setTheme(
                false,
                new Color(246, 238, 255),
                new Color(170, 125, 235),
                new Color(95, 55, 150)
        ));

        greenTheme.addActionListener(e -> setTheme(
                false,
                new Color(236, 255, 242),
                new Color(105, 190, 135),
                new Color(40, 120, 75)
        ));

        darkTheme.addActionListener(e -> toggleDarkMode());

        grid.add(pinkTheme);
        grid.add(purpleTheme);
        grid.add(greenTheme);
        grid.add(darkTheme);

        page.add(grid, BorderLayout.CENTER);

        return page;
    }

    // ======================================================
    // MUSIC PAGE
    // ======================================================

    private JPanel createMusicPage() {
        RoundPanel page = pageBase("🎵 Music");

        JPanel music = new JPanel();
        music.setOpaque(false);
        music.setLayout(new BoxLayout(music, BoxLayout.Y_AXIS));

        musicLabel = new JLabel("Now Playing: Daydream Lofi Journal Mix 🎶", SwingConstants.CENTER);
        musicLabel.setFont(new Font("Serif", Font.BOLD, 28));
        musicLabel.setForeground(textPink);
        musicLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        musicSlider = new JSlider(0, 100, 30);
        musicSlider.setOpaque(false);
        musicSlider.setMaximumSize(new Dimension(500, 50));

        JButton play = topButton("▶ Play / Pause");
        play.setAlignmentX(Component.CENTER_ALIGNMENT);
        play.addActionListener(e -> toggleMusic());

        JTextArea playlists = new JTextArea(
                "Playlist ideas:\n\n" +
                        "1. Sunflower - Rex Orange County\n" +
                        "2. Soft morning playlist\n" +
                        "3. Rainy day writing music\n" +
                        "4. Paramore acoustic vibes\n\n" +
                        "This music page is functional as a dashboard. Real MP3 playback needs extra libraries, but this can be expanded later."
        );

        playlists.setFont(new Font("Serif", Font.PLAIN, 20));
        playlists.setLineWrap(true);
        playlists.setWrapStyleWord(true);

        music.add(Box.createVerticalStrut(30));
        music.add(musicLabel);
        music.add(Box.createVerticalStrut(20));
        music.add(musicSlider);
        music.add(Box.createVerticalStrut(20));
        music.add(play);

        page.add(music, BorderLayout.NORTH);
        page.add(new JScrollPane(playlists), BorderLayout.CENTER);

        return page;
    }

    // ======================================================
    // SETTINGS PAGE
    // ======================================================

    private JPanel createSettingsPage() {
        RoundPanel page = pageBase("⚙ Settings");

        JPanel grid = new JPanel(new GridLayout(8, 1, 12, 12));
        grid.setOpaque(false);

        JButton changePassword = topButton("Change Password");
        JButton clearAutosave = topButton("Clear Autosave");
        JButton clearMoodLog = topButton("Clear Mood Log");
        JButton showFolder = topButton("Show My Save Folder Path");
        JButton resetText = topButton("Reset Current Entry");
        JButton deleteAll = topButton("Delete ALL My Saved Entries");
        JButton logout = topButton("Log Out");
        JButton exit = topButton("Exit App");

        changePassword.addActionListener(e -> changePassword());
        clearAutosave.addActionListener(e -> clearAutosave());
        clearMoodLog.addActionListener(e -> clearMoodLog());
        showFolder.addActionListener(e -> JOptionPane.showMessageDialog(this, "Your files save here:\n" + userFolder));
        resetText.addActionListener(e -> journalText.setText(todayTitle() + " ✨\n\nDear Journal,\n\n"));
        deleteAll.addActionListener(e -> deleteAllEntries());
        logout.addActionListener(e -> logout());
        exit.addActionListener(e -> System.exit(0));

        grid.add(changePassword);
        grid.add(clearAutosave);
        grid.add(clearMoodLog);
        grid.add(showFolder);
        grid.add(resetText);
        grid.add(deleteAll);
        grid.add(logout);
        grid.add(exit);

        page.add(grid, BorderLayout.CENTER);

        return page;
    }

    // ======================================================
    // RIGHT PANEL
    // ======================================================

    private JPanel createRightPanel() {
        JPanel right = new JPanel();
        right.setOpaque(false);
        right.setLayout(new BoxLayout(right, BoxLayout.Y_AXIS));
        right.setPreferredSize(new Dimension(245, 0));

        CalendarBubble cal = new CalendarBubble();
        cal.setMaximumSize(new Dimension(245, 230));

        right.add(cal);
        right.add(Box.createVerticalStrut(10));

        RoundPanel mood = new RoundPanel(new Color(255, 243, 248), 22);
        mood.setMaximumSize(new Dimension(245, 125));
        mood.setLayout(new GridLayout(3, 1));

        mood.add(centerLabel("🌸 Mood Tracker 🌸", 17, true));

        statMoodCounts = centerLabel("😊 0   😔 0   😴 0", 14, false);

        mood.add(statMoodCounts);
        mood.add(centerLabel("From saved mood logs", 12, false));

        right.add(mood);
        right.add(Box.createVerticalStrut(10));

        RoundPanel stats = new RoundPanel(new Color(255, 243, 248), 22);
        stats.setMaximumSize(new Dimension(245, 170));
        stats.setLayout(new GridLayout(5, 1));

        stats.add(centerLabel("🌷 This Month’s Stats", 16, true));

        statEntries = centerLabel("📖 Entries Written: 0", 14, false);
        statWords = centerLabel("✏ Words Written: 0", 14, false);
        statDays = centerLabel("📅 Days Active: 0", 14, false);
        statStreak = centerLabel("🔥 Current Streak: 0 days", 14, false);

        stats.add(statEntries);
        stats.add(statWords);
        stats.add(statDays);
        stats.add(statStreak);

        right.add(stats);
        right.add(Box.createVerticalStrut(10));

        RoundPanel quick = new RoundPanel(new Color(255, 243, 248), 22);
        quick.setMaximumSize(new Dimension(245, 105));
        quick.setLayout(new FlowLayout());

        quick.add(new JLabel("Quick Stickers"));

        for (String s : new String[]{"🌸", "💗", "🎀", "🌹", "⭐"}) {
            JButton b = smallButton(s);
            b.addActionListener(e -> insertSticker(((JButton) e.getSource()).getText()));
            quick.add(b);
        }

        right.add(quick);

        return right;
    }

    private JLabel createFooter() {
        JLabel footer = new JLabel(
                "🔒 Account: " + currentUser + "     |     Your journal is separate, safe, and autosaved     |     Made with 💖 and lots of 🌸",
                SwingConstants.CENTER
        );
        footer.setFont(new Font("SansSerif", Font.PLAIN, 13));
        footer.setForeground(textPink);

        return footer;
    }

    // ======================================================
    // JOURNAL FUNCTIONS
    // ======================================================

    private void newEntry() {
        if (journalText.getText().trim().length() > 20) {
            int choice = JOptionPane.showConfirmDialog(
                    this,
                    "Save your current entry first?",
                    "New Entry",
                    JOptionPane.YES_NO_CANCEL_OPTION
            );

            if (choice == JOptionPane.CANCEL_OPTION) return;
            if (choice == JOptionPane.YES_OPTION) saveEntry();
        }

        currentEntryFileName = null;
        journalText.setText(todayTitle() + " ✨\n\nDear Journal,\n\n");
        updateWordCount();
        autosave();
    }

    private void saveEntry() {
        try {
            if (currentEntryFileName == null) {
                currentEntryFileName = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")) + ".txt";
            }

            String saved = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd h:mm:ss a"));

            String content =
                    "Date: " + LocalDate.now() + "\n" +
                    "Saved: " + saved + "\n" +
                    "User: " + currentUser + "\n" +
                    "Mood: " + moodBox.getSelectedItem() + "\n" +
                    "Weather: " + weatherBox.getSelectedItem() + "\n\n" +
                    journalText.getText();

            Path file = entriesFolder.resolve(currentEntryFileName);

            Files.write(file, content.getBytes(StandardCharsets.UTF_8));

            saveMoodFromJournal();
            autosave();
            refreshStats();
            refreshGallery();
            refreshAnalytics();

            JOptionPane.showMessageDialog(this, "Saved successfully 🌸\n" + currentEntryFileName);

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Could not save entry.");
        }
    }

    private void openEntryDialog() {
        JFileChooser chooser = new JFileChooser(entriesFolder.toFile());
        chooser.setDialogTitle("Open Journal Entry");

        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            openEntry(chooser.getSelectedFile().toPath());
        }
    }

    private void openEntry(Path path) {
        try {
            String text = new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
            journalText.setText(text);
            currentEntryFileName = path.getFileName().toString();
            updateWordCount();
            cardLayout.show(pages, "journal");

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Could not open entry.");
        }
    }

    private void exportPDF() {
        try {
            boolean done = journalText.print();

            if (done) {
                JOptionPane.showMessageDialog(
                        this,
                        "Choose 'Microsoft Print to PDF' in the print window to save it as a PDF."
                );
            }

        } catch (PrinterException e) {
            JOptionPane.showMessageDialog(this, "Could not open print/PDF menu.");
        }
    }

    private void lockJournal() {
        autosave();
        dispose();
        SwingUtilities.invokeLater(Journal::new);
    }

    private void logout() {
        autosave();
        dispose();
        SwingUtilities.invokeLater(Journal::new);
    }

    private void changePassword() {
        JPasswordField oldPass = new JPasswordField();
        JPasswordField newPass = new JPasswordField();
        JPasswordField confirmPass = new JPasswordField();

        JPanel form = new JPanel(new GridLayout(6, 1, 5, 5));

        form.add(new JLabel("Current password:"));
        form.add(oldPass);
        form.add(new JLabel("New password:"));
        form.add(newPass);
        form.add(new JLabel("Confirm new password:"));
        form.add(confirmPass);

        int result = JOptionPane.showConfirmDialog(
                this,
                form,
                "Change Password",
                JOptionPane.OK_CANCEL_OPTION
        );

        if (result != JOptionPane.OK_OPTION) return;

        Properties accounts = loadAccounts();

        String old = new String(oldPass.getPassword());
        String n = new String(newPass.getPassword());
        String c = new String(confirmPass.getPassword());

        if (!accounts.getProperty(currentUser).equals(hashPassword(old))) {
            JOptionPane.showMessageDialog(this, "Current password is wrong.");
            return;
        }

        if (n.isEmpty() || !n.equals(c)) {
            JOptionPane.showMessageDialog(this, "New passwords do not match or are blank.");
            return;
        }

        accounts.setProperty(currentUser, hashPassword(n));
        saveAccounts(accounts);

        JOptionPane.showMessageDialog(this, "Password changed 🌸");
    }

    private void clearAutosave() {
        try {
            Files.deleteIfExists(autosaveFile);
            JOptionPane.showMessageDialog(this, "Autosave cleared.");

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Could not clear autosave.");
        }
    }

    private void clearMoodLog() {
        try {
            Files.deleteIfExists(moodLogFile);
            refreshStats();
            JOptionPane.showMessageDialog(this, "Mood log cleared.");

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Could not clear mood log.");
        }
    }

    private void deleteAllEntries() {
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Delete ALL saved entries for this account?",
                "Delete All",
                JOptionPane.YES_NO_OPTION
        );

        if (confirm != JOptionPane.YES_OPTION) return;

        try {
            for (Path p : getEntryFiles()) {
                Files.deleteIfExists(p);
            }

            refreshGallery();
            refreshAnalytics();
            refreshStats();

            JOptionPane.showMessageDialog(this, "All saved entries deleted.");

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Could not delete all entries.");
        }
    }

    // ======================================================
    // MOOD FUNCTIONS
    // ======================================================

    private void saveMoodLog() {
        try {
            String line =
                    LocalDate.now() + "," +
                    LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd h:mm:ss a")) + "," +
                    moodPageBox.getSelectedItem() + "," +
                    moodNotes.getText().replace("\n", " ").replace(",", " ") + "\n";

            Files.write(
                    moodLogFile,
                    line.getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
            );

            refreshStats();

            JOptionPane.showMessageDialog(this, "Mood saved 🌸");

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Could not save mood.");
        }
    }

    private void saveMoodFromJournal() {
        try {
            String line =
                    LocalDate.now() + "," +
                    LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd h:mm:ss a")) + "," +
                    moodBox.getSelectedItem() + "," +
                    "Saved with journal entry\n";

            Files.write(
                    moodLogFile,
                    line.getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
            );

        } catch (Exception ignored) {}
    }

    // ======================================================
    // GALLERY FUNCTIONS
    // ======================================================

    private void refreshGallery() {
        if (galleryModel == null) return;

        galleryModel.setRowCount(0);

        for (Path p : getEntryFiles()) {
            try {
                String content = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);

                LocalDate date = extractDate(content, p);
                String saved = extractSaved(content, p);
                int words = countWords(stripMetadata(content));

                galleryModel.addRow(new Object[]{
                        saved,
                        date,
                        words,
                        p.getFileName().toString()
                });

            } catch (Exception ignored) {}
        }
    }

    private void previewSelectedEntry() {
        if (galleryTable == null || galleryPreview == null) return;

        int row = galleryTable.getSelectedRow();

        if (row < 0) return;

        String fileName = String.valueOf(galleryModel.getValueAt(row, 3));
        Path file = entriesFolder.resolve(fileName);

        try {
            galleryPreview.setText(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
            galleryPreview.setCaretPosition(0);

        } catch (Exception e) {
            galleryPreview.setText("Could not preview this entry.");
        }
    }

    private void openSelectedGalleryEntry() {
        int row = galleryTable.getSelectedRow();

        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Pick an entry first.");
            return;
        }

        String fileName = String.valueOf(galleryModel.getValueAt(row, 3));

        openEntry(entriesFolder.resolve(fileName));
    }

    private void deleteSelectedGalleryEntry() {
        int row = galleryTable.getSelectedRow();

        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Pick an entry first.");
            return;
        }

        String fileName = String.valueOf(galleryModel.getValueAt(row, 3));

        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Delete this entry?\n" + fileName,
                "Delete",
                JOptionPane.YES_NO_OPTION
        );

        if (confirm != JOptionPane.YES_OPTION) return;

        try {
            Files.deleteIfExists(entriesFolder.resolve(fileName));

            refreshGallery();
            refreshAnalytics();
            refreshStats();

            galleryPreview.setText("Entry deleted.");

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Could not delete entry.");
        }
    }

    // ======================================================
    // ANALYTICS FUNCTIONS
    // ======================================================

    private void refreshAnalytics() {
        if (analyticsModel == null) return;

        analyticsModel.setRowCount(0);

        for (Path p : getEntryFiles()) {
            try {
                String content = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);

                analyticsModel.addRow(new Object[]{
                        extractDate(content, p),
                        extractSaved(content, p),
                        p.getFileName().toString(),
                        countWords(stripMetadata(content))
                });

            } catch (Exception ignored) {}
        }
    }

    private void refreshStats() {
        Stats s = calculateStats();

        if (statEntries != null) statEntries.setText("📖 Entries Written: " + s.entries);
        if (statWords != null) statWords.setText("✏ Words Written: " + s.words);
        if (statDays != null) statDays.setText("📅 Days Active: " + s.activeDays);
        if (statStreak != null) statStreak.setText("🔥 Current Streak: " + s.streak + " days");
        if (statMoodCounts != null) statMoodCounts.setText(s.moodSummary);
    }

    private Stats calculateStats() {
        Stats s = new Stats();

        YearMonth current = YearMonth.now();
        Set<LocalDate> activeDates = new TreeSet<>();

        Map<String, Integer> moods = new LinkedHashMap<>();
        moods.put("😊", 0);
        moods.put("😔", 0);
        moods.put("😴", 0);
        moods.put("😡", 0);
        moods.put("😌", 0);
        moods.put("😰", 0);
        moods.put("🤩", 0);

        for (Path p : getEntryFiles()) {
            try {
                String content = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
                LocalDate d = extractDate(content, p);

                if (YearMonth.from(d).equals(current)) {
                    s.entries++;
                    s.words += countWords(stripMetadata(content));
                    activeDates.add(d);
                }

            } catch (Exception ignored) {}
        }

        if (Files.exists(moodLogFile)) {
            try {
                for (String line : Files.readAllLines(moodLogFile, StandardCharsets.UTF_8)) {
                    String[] parts = line.split(",", 4);

                    if (parts.length >= 3) {
                        LocalDate d = LocalDate.parse(parts[0]);

                        if (YearMonth.from(d).equals(current)) {
                            String emoji = parts[2].trim().split(" ")[0];
                            moods.put(emoji, moods.getOrDefault(emoji, 0) + 1);
                            activeDates.add(d);
                        }
                    }
                }

            } catch (Exception ignored) {}
        }

        s.activeDays = activeDates.size();
        s.streak = calculateStreak(activeDates);

        StringBuilder sb = new StringBuilder();

        for (String k : moods.keySet()) {
            sb.append(k).append(" ").append(moods.get(k)).append("   ");
        }

        s.moodSummary = sb.toString();

        return s;
    }

    private int calculateStreak(Set<LocalDate> dates) {
        int streak = 0;
        LocalDate day = LocalDate.now();

        while (dates.contains(day)) {
            streak++;
            day = day.minusDays(1);
        }

        return streak;
    }

    // ======================================================
    // FILE HELPERS
    // ======================================================

    private List<Path> getEntryFiles() {
        List<Path> files = new ArrayList<>();

        try (DirectoryStream<Path> stream = Files.newDirectoryStream(entriesFolder, "*.txt")) {
            for (Path p : stream) {
                files.add(p);
            }

        } catch (Exception ignored) {}

        files.sort((a, b) -> {
            try {
                return Files.getLastModifiedTime(b).compareTo(Files.getLastModifiedTime(a));
            } catch (Exception e) {
                return 0;
            }
        });

        return files;
    }

    private LocalDate extractDate(String content, Path path) {
        try {
            for (String line : content.split("\n")) {
                if (line.startsWith("Date:")) {
                    return LocalDate.parse(line.replace("Date:", "").trim());
                }
            }

        } catch (Exception ignored) {}

        try {
            return LocalDate.parse(path.getFileName().toString().substring(0, 10));
        } catch (Exception ignored) {}

        return LocalDate.now();
    }

    private String extractSaved(String content, Path path) {
        try {
            for (String line : content.split("\n")) {
                if (line.startsWith("Saved:")) {
                    return line.replace("Saved:", "").trim();
                }
            }

        } catch (Exception ignored) {}

        try {
            return Files.getLastModifiedTime(path).toString();
        } catch (Exception ignored) {}

        return "Unknown";
    }

    private String stripMetadata(String content) {
        int index = content.indexOf("\n\n");

        if (index >= 0) return content.substring(index + 2);

        return content;
    }

    private int countWords(String text) {
        String clean = text.trim();

        if (clean.isEmpty()) return 0;

        return clean.split("\\s+").length;
    }

    // ======================================================
    // AUTOSAVE + CLOCK
    // ======================================================

    private void updateWordCount() {
        if (wordCountLabel != null && journalText != null) {
            wordCountLabel.setText("Words: " + countWords(journalText.getText()));
        }
    }

    private void autosave() {
        try {
            Files.write(autosaveFile, journalText.getText().getBytes(StandardCharsets.UTF_8));

            if (autosaveLabel != null) {
                autosaveLabel.setText("● Autosaved " + LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a")));
                autosaveLabel.setForeground(new Color(30, 150, 55));
            }

        } catch (Exception ignored) {}
    }

    private void loadAutosave() {
        if (!Files.exists(autosaveFile)) return;

        try {
            journalText.setText(new String(Files.readAllBytes(autosaveFile), StandardCharsets.UTF_8));
            updateWordCount();

        } catch (Exception ignored) {}
    }

    private void startAutosave() {
        new javax.swing.Timer(5000, e -> autosave()).start();
    }

    private void startClock() {
        new javax.swing.Timer(1000, e -> {
            LocalDateTime now = LocalDateTime.now();

            if (clockLabel != null) {
                clockLabel.setText(
                        "<html><center>🕒 " +
                                now.format(DateTimeFormatter.ofPattern("hh:mm:ss a")) +
                                "<br>" +
                                now.format(DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy")) +
                                " 🌸</center></html>"
                );
            }
        }).start();
    }

    // ======================================================
    // STICKERS, MUSIC, THEMES
    // ======================================================

    private void stickerPopup() {
        String[] stickers = {
                "🌸", "💗", "✨", "🎀",
                "🌷", "⭐", "🦋", "☁",
                "🍓", "🌙", "😊", "💌",
                "🌻", "🧸", "🍰", "🕯"
        };

        String s = (String) JOptionPane.showInputDialog(
                this,
                "Pick a sticker:",
                "Stickers",
                JOptionPane.PLAIN_MESSAGE,
                null,
                stickers,
                stickers[0]
        );

        if (s != null) insertSticker(s);
    }

    private void insertSticker(String s) {
        if (journalText == null) return;

        journalText.insert(s, journalText.getCaretPosition());
        journalText.requestFocus();
    }

    private void updateEditorFont(int style) {
        String f = String.valueOf(fontBox.getSelectedItem());
        int size = Integer.parseInt(String.valueOf(sizeBox.getSelectedItem()));

        journalText.setFont(new Font(f, style, size));
    }

    private void toggleMusic() {
        musicPlaying = !musicPlaying;

        if (musicLabel != null) {
            musicLabel.setText(
                    musicPlaying
                            ? "Now Playing: Daydream Lofi Journal Mix 🎶"
                            : "Paused: Daydream Lofi Journal Mix 🎵"
            );
        }

        JOptionPane.showMessageDialog(this, musicPlaying ? "Music dashboard: Playing 🎵" : "Music dashboard: Paused");
    }

    private void setTheme(boolean dark, Color bgColor, Color buttonColor, Color textColor) {
        darkMode = dark;
        lightPink = bgColor;
        hotPink = buttonColor;
        textPink = textColor;

        saveSettings();
        applyTheme();
        repaint();
    }

    private void toggleDarkMode() {
        darkMode = !darkMode;

        if (darkMode) {
            setTheme(
                    true,
                    new Color(45, 35, 50),
                    new Color(170, 95, 170),
                    new Color(255, 215, 240)
            );
        } else {
            setTheme(
                    false,
                    new Color(255, 241, 247),
                    new Color(244, 91, 152),
                    new Color(150, 35, 88)
            );
        }
    }

    private void applyTheme() {
        if (journalText != null) {
            journalText.setBackground(darkMode ? new Color(40, 35, 45) : Color.WHITE);
            journalText.setForeground(darkMode ? Color.WHITE : ink);
        }

        if (background != null) {
            background.setBackground(lightPink);
        }

        SwingUtilities.updateComponentTreeUI(this);
    }

    // ======================================================
    // TEXT HELPERS
    // ======================================================

    private String todayTitle() {
        return LocalDate.now().format(DateTimeFormatter.ofPattern("MMMM d, yyyy"));
    }

    private String makeCalendar() {
        YearMonth month = YearMonth.now();
        LocalDate first = month.atDay(1);

        StringBuilder sb = new StringBuilder();

        sb.append("          ").append(month.getMonth()).append(" ").append(month.getYear()).append("\n\n");
        sb.append("Sun   Mon   Tue   Wed   Thu   Fri   Sat\n");

        int start = first.getDayOfWeek().getValue() % 7;

        for (int i = 0; i < start; i++) {
            sb.append("      ");
        }

        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            sb.append(String.format("%-6d", day));

            if ((day + start) % 7 == 0) {
                sb.append("\n");
            }
        }

        return sb.toString();
    }

    // ======================================================
    // UI HELPERS
    // ======================================================

    private RoundPanel pageBase(String title) {
        RoundPanel page = new RoundPanel(new Color(255, 249, 252), 26);
        page.setLayout(new BorderLayout(15, 15));
        page.setBorder(new EmptyBorder(18, 18, 18, 18));

        JLabel heading = new JLabel(title, SwingConstants.CENTER);
        heading.setFont(new Font("Serif", Font.BOLD, 36));
        heading.setForeground(textPink);

        page.add(heading, BorderLayout.NORTH);

        return page;
    }

    private JButton topButton(String text) {
        JButton b = new JButton(text);

        b.setFont(new Font("SansSerif", Font.BOLD, 14));
        b.setFocusPainted(false);
        b.setBackground(new Color(255, 249, 252));
        b.setForeground(textPink);
        b.setBorder(new CompoundBorder(
                new LineBorder(borderPink, 1, true),
                new EmptyBorder(9, 12, 9, 12)
        ));

        return b;
    }

    private JButton navButton(String text) {
        JButton b = new JButton(text);

        b.setMaximumSize(new Dimension(210, 39));
        b.setAlignmentX(Component.CENTER_ALIGNMENT);
        b.setFont(new Font("SansSerif", Font.BOLD, 14));
        b.setFocusPainted(false);
        b.setBackground(new Color(255, 218, 232));
        b.setForeground(textPink);
        b.setBorder(new CompoundBorder(
                new LineBorder(borderPink, 1, true),
                new EmptyBorder(8, 10, 8, 10)
        ));

        return b;
    }

    private JButton cuteButton(String text) {
        JButton b = new JButton(text);

        b.setFocusPainted(false);
        b.setBackground(new Color(255, 249, 252));
        b.setForeground(textPink);
        b.setBorder(new LineBorder(borderPink, 1, true));

        return b;
    }

    private JButton smallButton(String text) {
        JButton b = topButton(text);
        b.setMargin(new Insets(3, 8, 3, 8));

        return b;
    }

    private JLabel centerLabel(String text, int size, boolean bold) {
        JLabel l = new JLabel(text, SwingConstants.CENTER);

        l.setFont(new Font("SansSerif", bold ? Font.BOLD : Font.PLAIN, size));
        l.setForeground(textPink);

        return l;
    }

    // ======================================================
    // STATS CLASS
    // ======================================================

    static class Stats {
        int entries;
        int words;
        int activeDays;
        int streak;
        String moodSummary = "😊 0   😔 0   😴 0";
    }

    // ======================================================
    // CUSTOM GRAPHICS
    // ======================================================

    class RoundPanel extends JPanel {
        Color color;
        int arc;

        RoundPanel(Color color, int arc) {
            this.color = color;
            this.arc = arc;
            setOpaque(false);
        }

        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g;

            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            g2.setColor(darkMode ? new Color(70, 55, 75) : color);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);

            g2.setColor(darkMode ? new Color(170, 120, 180) : borderPink);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);

            super.paintComponent(g);
        }
    }

    class BloomBackground extends JPanel {
        Random random = new Random();

        int[] x = new int[24];
        int[] y = new int[24];
        int[] speed = new int[24];

        BloomBackground() {
            setBackground(lightPink);

            for (int i = 0; i < x.length; i++) {
                x[i] = random.nextInt(1200);
                y[i] = random.nextInt(800);
                speed[i] = 1 + random.nextInt(2);
            }

            new javax.swing.Timer(70, e -> {
                for (int i = 0; i < y.length; i++) {
                    y[i] += speed[i];

                    if (y[i] > getHeight()) {
                        y[i] = -20;
                        x[i] = random.nextInt(Math.max(1, getWidth()));
                    }
                }

                repaint();
            }).start();
        }

        protected void paintComponent(Graphics g) {
            super.paintComponent(g);

            Graphics2D g2 = (Graphics2D) g;

            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            if (!darkMode) {
                GradientPaint gp = new GradientPaint(
                        0,
                        0,
                        new Color(255, 246, 250),
                        getWidth(),
                        getHeight(),
                        new Color(255, 218, 232)
                );

                g2.setPaint(gp);
                g2.fillRect(0, 0, getWidth(), getHeight());
            }

            for (int i = 0; i < x.length; i++) {
                drawTinyFlower(g2, x[i], y[i], 0.7);
            }
        }
    }

    class FlowerHeader extends JPanel {
        FlowerHeader() {
            setOpaque(false);
        }

        protected void paintComponent(Graphics g) {
            super.paintComponent(g);

            Graphics2D g2 = (Graphics2D) g;

            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            drawBigFlower(g2, 45, 42, 1.35);
            drawBigFlower(g2, 95, 35, 1.0);
            drawTinyFlower(g2, 140, 48, 1.1);
            drawLeaf(g2, 22, 18);
            drawLeaf(g2, 125, 20);
        }
    }

    class FlowerGarden extends JPanel {
        FlowerGarden() {
            setOpaque(false);
        }

        protected void paintComponent(Graphics g) {
            super.paintComponent(g);

            Graphics2D g2 = (Graphics2D) g;

            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            g2.setColor(new Color(175, 220, 130));
            g2.fillRoundRect(0, 40, getWidth(), 60, 35, 35);

            for (int x = 25; x < getWidth(); x += 55) {
                drawStemFlower(g2, x, 45 + (x % 18));
            }
        }
    }

    class CalendarBubble extends JPanel {
        CalendarBubble() {
            setOpaque(false);
            setPreferredSize(new Dimension(245, 230));
        }

        protected void paintComponent(Graphics g) {
            super.paintComponent(g);

            Graphics2D g2 = (Graphics2D) g;

            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            g2.setColor(darkMode ? new Color(70, 55, 75) : new Color(255, 243, 248));
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 22, 22);

            g2.setColor(borderPink);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 22, 22);

            YearMonth month = YearMonth.now();
            LocalDate today = LocalDate.now();

            g2.setColor(textPink);
            g2.setFont(new Font("SansSerif", Font.BOLD, 18));
            g2.drawString("🌸 Calendar 🌸", 48, 30);

            g2.setFont(new Font("SansSerif", Font.BOLD, 14));
            g2.drawString(month.getMonth().toString() + " " + month.getYear(), 75, 58);

            String[] days = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};

            int startX = 18;
            int startY = 84;
            int cell = 30;

            g2.setFont(new Font("SansSerif", Font.BOLD, 11));

            for (int i = 0; i < days.length; i++) {
                g2.drawString(days[i], startX + i * cell, startY);
            }

            int start = month.atDay(1).getDayOfWeek().getValue() % 7;
            int length = month.lengthOfMonth();

            g2.setFont(new Font("SansSerif", Font.PLAIN, 12));

            for (int d = 1; d <= length; d++) {
                int index = start + d - 1;
                int col = index % 7;
                int row = index / 7;

                int x = startX + col * cell;
                int y = startY + 25 + row * 23;

                if (d == today.getDayOfMonth()) {
                    g2.setColor(hotPink);
                    g2.fillOval(x - 6, y - 16, 25, 25);
                    g2.setColor(Color.WHITE);
                } else {
                    g2.setColor(darkMode ? Color.WHITE : ink);
                }

                g2.drawString(String.valueOf(d), x, y);
            }
        }
    }

    // ======================================================
    // FLOWER DRAWING METHODS
    // ======================================================

    private void drawStemFlower(Graphics2D g2, int x, int y) {
        g2.setStroke(new BasicStroke(3));
        g2.setColor(new Color(80, 160, 80));
        g2.drawLine(x, y + 35, x, y);

        drawTinyFlower(g2, x - 8, y - 8, 1.2);
    }

    private void drawBigFlower(Graphics2D g2, int x, int y, double scale) {
        AffineTransform old = g2.getTransform();

        g2.translate(x, y);
        g2.scale(scale, scale);

        drawTinyFlower(g2, -8, -8, 1.6);

        g2.setTransform(old);
    }

    private void drawTinyFlower(Graphics2D g2, int x, int y, double scale) {
        AffineTransform old = g2.getTransform();

        g2.translate(x, y);
        g2.scale(scale, scale);

        g2.setColor(new Color(255, 135, 185, 185));
        g2.fillOval(-10, -4, 14, 14);
        g2.fillOval(4, -4, 14, 14);
        g2.fillOval(-3, -14, 14, 14);
        g2.fillOval(-3, 6, 14, 14);

        g2.setColor(new Color(255, 225, 80, 220));
        g2.fillOval(0, 0, 8, 8);

        g2.setTransform(old);
    }

    private void drawLeaf(Graphics2D g2, int x, int y) {
        g2.setColor(new Color(130, 185, 95));
        g2.fillOval(x, y, 25, 12);
    }

    // ======================================================
    // MAIN METHOD
    // ======================================================

    public static void main(String[] args) {
        SwingUtilities.invokeLater(Journal::new);
    }
}