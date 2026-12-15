package ui.swing;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

public final class SwingMain {
    private SwingMain() {
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                String host = System.getenv().getOrDefault("PENSWORK_SERVER_HOST", "127.0.0.1");
                int port = Integer.parseInt(System.getenv().getOrDefault("PENSWORK_SERVER_PORT", "5050"));
                if (host.isBlank() || port < 1 || port > 65_535) {
                    throw new IllegalArgumentException("Адрес или порт сервера указан неверно");
                }
                SwingStyle.loadFont();
                new PensworkWindow(host, port).setVisible(true);
            } catch (IllegalArgumentException error) {
                JOptionPane.showMessageDialog(null,
                        "Проверь PENSWORK_SERVER_HOST и PENSWORK_SERVER_PORT.",
                        "Настройки подключения", JOptionPane.ERROR_MESSAGE);
            }
        });
    }
}
