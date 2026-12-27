package com.asbestosstar.tlmodloader.api;

import com.asbestosstar.tlmodloader.TLLaunchWrapper;
import java.awt.BorderLayout;
import java.awt.Desktop;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

/** Contributions to TLModLoader's File menu. */
public final class TLMenu {
	private record Entry(String translationKey, Runnable action) { }

	private static final Map<String, Entry> ENTRIES = new LinkedHashMap<>();
	private static final String FILE_MENU_PROPERTY = "tlmodloader.fileMenu";
	private static WeakReference<JFrame> launcher = new WeakReference<>(null);

	static {
		ENTRIES.put("tlmodloader:about", new Entry("tlmodloader:about", TLMenu::showAbout));
	}

	private TLMenu() { }

	/** Adds an action to File. Use a unique {@code modid:item} ID. Actions run on the Swing EDT. */
	public static void addFileItem(String id, String translationKey, Runnable action) {
		if (!id.matches("[^:]+:[^:]+") || id.startsWith("tlmodloader:")) {
			throw new IllegalArgumentException("Expected a mod-owned menu item ID: " + id);
		}
		Entry entry = new Entry(Objects.requireNonNull(translationKey), Objects.requireNonNull(action));
		synchronized (ENTRIES) {
			if (ENTRIES.putIfAbsent(id, entry) != null) throw new IllegalArgumentException("Duplicate menu item: " + id);
		}
		refresh();
	}

	/** Internal integration hook used by the launcher Mixin. */
	public static void updateLauncherMenu(JFrame frame, Locale locale) {
		onEdt(() -> {
			launcher = new WeakReference<>(frame);
			TLLocalization.updateLauncherLocale(locale);
			render();
		});
	}

	static void refresh() {
		onEdt(TLMenu::render);
	}

	private static void render() {
		JFrame frame = launcher.get();
		if (frame == null) return;
		JMenuBar bar = frame.getJMenuBar();
		if (bar == null) {
			bar = new JMenuBar();
			frame.setJMenuBar(bar);
		}
		JMenu file = (JMenu) bar.getClientProperty(FILE_MENU_PROPERTY);
		if (file == null) {
			file = new JMenu();
			bar.putClientProperty(FILE_MENU_PROPERTY, file);
			bar.add(file);
		}
		file.setText(TLLocalization.translate("tlmodloader:file"));
		file.removeAll();
		List<Entry> entries;
		synchronized (ENTRIES) {
			entries = List.copyOf(ENTRIES.values());
		}
		for (Entry entry : entries) {
			JMenuItem item = new JMenuItem(TLLocalization.translate(entry.translationKey()));
			item.addActionListener(event -> entry.action().run());
			file.add(item);
		}
		bar.revalidate();
		bar.repaint();
	}

	private static void showAbout() {
		JFrame frame = launcher.get();
		JButton open = new JButton(TLLocalization.translate("tlmodloader:about.openMods"));
		open.addActionListener(event -> openModsDirectory(open));
		JPanel actions = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEADING, 0, 0));
		actions.add(open);
		JPanel panel = new JPanel(new BorderLayout(0, 10));
		panel.add(actions, BorderLayout.CENTER);
		JOptionPane.showMessageDialog(frame, new Object[] { TLLocalization.translate("tlmodloader:about.description"), panel },
				TLLocalization.translate("tlmodloader:about"), JOptionPane.INFORMATION_MESSAGE);
	}

	private static void openModsDirectory(JButton parent) {
		Path directory = TLLaunchWrapper.getModsDirectory();
		try {
			Files.createDirectories(directory);
			if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
				throw new UnsupportedOperationException("Desktop file opening is unavailable");
			}
			Desktop.getDesktop().open(directory.toFile());
		} catch (IOException | UnsupportedOperationException | IllegalArgumentException | SecurityException ex) {
			javax.swing.JTextField path = new javax.swing.JTextField(directory.toString(), 36);
			path.setEditable(false);
			JOptionPane.showMessageDialog(parent,
					new Object[] { TLLocalization.translate("tlmodloader:about.openModsFailed"), path },
					TLLocalization.translate("tlmodloader:about"), JOptionPane.WARNING_MESSAGE);
		}
	}

	private static void onEdt(Runnable action) {
		if (SwingUtilities.isEventDispatchThread()) action.run();
		else SwingUtilities.invokeLater(action);
	}
}
