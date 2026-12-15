package ui.swing;

import model.PensionType;
import model.Portal.Registration;
import ui.swing.WorkspacePanel.Page;

import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.util.Arrays;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

final class PensworkWindow extends JFrame {
    private static final String AUTH = "auth";
    private static final String WELCOME = "welcome";
    private static final String WORKSPACE = "workspace";
    private static final int HEARTBEAT_SECONDS = 4;
    private static final int WELCOME_HOLD_MS = 1000;
    private static final int WELCOME_FADE_MS = 1000;

    private final String host;
    private final int port;
    private final CardLayout cards = new CardLayout();
    private final JPanel root = new JPanel(cards);
    private final AuthPanel auth = new AuthPanel(this::login, this::register);
    private final JPanel workspaceHost = new JPanel(new BorderLayout());
    private final JLabel greeting = SwingStyle.label("", 48, Font.PLAIN, Color.BLACK);
    private final ScheduledExecutorService network = Executors.newSingleThreadScheduledExecutor(task -> {
        var thread = new Thread(task, "penswork-swing-network");
        thread.setDaemon(true);
        return thread;
    });

    private long sessionVersion;
    private volatile long viewVersion;
    private boolean closed;
    private boolean saving;
    private WorkspacePanel workspace;
    private Page selectedPage;
    private PensionType pensionType = PensionType.STANDARD;
    private TcpSession connection;
    private long connectionVersion;

    PensworkWindow(String host, int port) {
        super("Penswork");
        this.host = host;
        this.port = port;

        var welcome = new JPanel(new BorderLayout());
        welcome.setBackground(Color.WHITE);
        greeting.setHorizontalAlignment(SwingConstants.CENTER);
        greeting.putClientProperty("html.disable", true);
        welcome.add(greeting);
        root.add(auth, AUTH);
        root.add(welcome, WELCOME);
        root.add(workspaceHost, WORKSPACE);
        setContentPane(root);

        var available = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setMinimumSize(new Dimension(Math.min(980, available.width), Math.min(640, available.height)));
        setSize(Math.min(1920, available.width), Math.min(1080, available.height));
        setLocationByPlatform(true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                closed = true;
                network.execute(PensworkWindow.this::closeConnection);
                network.shutdown();
            }
        });

        network.scheduleWithFixedDelay(this::heartbeat, HEARTBEAT_SECONDS, HEARTBEAT_SECONDS, TimeUnit.SECONDS);
        showLogin(null);
    }

    private void login(String username, char[] password) {
        long token = ++sessionVersion;
        network.execute(() -> {
            closeConnection();
            try {
                connection = TcpSession.connect(host, port);
                connectionVersion = token;
                var identity = connection.login(username, password);
                SwingUtilities.invokeLater(() -> {
                    if (isSession(token)) {
                        welcome(identity, token);
                    }
                });
            } catch (TcpSession.ServerError error) {
                closeConnection();
                showLoginIfCurrent(token, error.getMessage());
            } catch (IOException error) {
                closeConnection();
                showLoginIfCurrent(token, "Не удалось связаться с сервером.");
            } finally {
                Arrays.fill(password, '\0');
            }
        });
    }

    private void register(Registration registration, char[] password) {
        long session = ++sessionVersion;
        network.execute(() -> {
            try (var client = TcpSession.connect(host, port)) {
                client.register(registration, password);
                SwingUtilities.invokeLater(() -> {
                    if (isSession(session)) auth.registered(registration.email());
                });
            } catch (TcpSession.ServerError error) {
                registrationError(session, error.getMessage());
            } catch (IOException error) {
                registrationError(session, "Не удалось связаться с сервером.");
            } finally {
                Arrays.fill(password, '\0');
            }
        });
    }

    private void registrationError(long session, String message) {
        SwingUtilities.invokeLater(() -> {
            if (isSession(session)) auth.registrationError(message);
        });
    }

    private void welcome(TcpSession.Identity identity, long token) {
        greeting.setText("Добро пожаловать, " + identity.fullName());
        greeting.setForeground(Color.BLACK);
        cards.show(root, WELCOME);
        long started = System.nanoTime();
        var animation = new Timer(16, event -> {
            var timer = (Timer) event.getSource();
            if (!isSession(token)) {
                timer.stop();
                return;
            }
            long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
            if (elapsed >= WELCOME_HOLD_MS + WELCOME_FADE_MS) {
                timer.stop();
                openWorkspace(identity);
            } else if (elapsed >= WELCOME_HOLD_MS) {
                int shade = (int) (255 * (elapsed - WELCOME_HOLD_MS) / WELCOME_FADE_MS);
                greeting.setForeground(new Color(shade, shade, shade));
            }
        });
        animation.start();
    }

    private void openWorkspace(TcpSession.Identity identity) {
        pensionType = PensionType.STANDARD;
        workspace = new WorkspacePanel(identity, this::showPage, type -> {
            pensionType = type;
            showPage(Page.FORECAST);
        }, this::logout, this::perform, this::statistics);
        workspaceHost.removeAll();
        workspaceHost.add(workspace);
        cards.show(root, WORKSPACE);
        showPage(Page.forRole(identity.role()).getFirst());
        workspaceHost.revalidate();
    }

    private void showPage(Page page) {
        selectedPage = page;
        viewVersion++;
        workspace.show(page, pensionType);
        switch (page) {
            case FORECAST -> {
                var requestedType = pensionType;
                load(client -> client.timeline(requestedType), WorkspacePanel::showForecast);
            }
            case NOTICES -> load(TcpSession::notices, WorkspacePanel::showNotices);
            case HISTORY -> load(TcpSession::employmentHistory, WorkspacePanel::showEmploymentHistory);
            case OWN_APPLICATIONS -> load(client -> client.applications(false), WorkspacePanel::showApplications);
            case ALL_APPLICATIONS -> load(client -> client.applications(true),
                    WorkspacePanel::showApplications);
            case ADMIN_HOME -> load(TcpSession::dashboard, WorkspacePanel::showDashboard);
            case USERS -> load(TcpSession::users, WorkspacePanel::showUsers);
            case JOBS -> load(client -> client.vacancies(false), WorkspacePanel::showVacancies);
            case EMPLOYER_JOBS -> load(client -> client.vacancies(true), WorkspacePanel::showVacancies);
            case RESPONSES -> load(TcpSession::vacancyResponses, WorkspacePanel::showResponses);
        }
    }

    private void statistics() {
        load(TcpSession::pensionStatistics, WorkspacePanel::showStatistics);
    }

    private void perform(WorkspaceAction action) {
        if (saving || workspace == null) return;
        saving = true;
        long session = sessionVersion;
        workspace.saving();
        network.execute(() -> {
            if (connection == null || connectionVersion != session) return;
            try {
                action.run(connection);
                SwingUtilities.invokeLater(() -> {
                    if (!isSession(session)) return;
                    saving = false;
                    showPage(selectedPage);
                });
            } catch (TcpSession.ServerError error) {
                if (error.requiresLogin()) {
                    connectionLost(session);
                } else {
                    SwingUtilities.invokeLater(() -> {
                        if (!isSession(session)) return;
                        saving = false;
                        workspace.showError(error.getMessage());
                    });
                }
            } catch (IOException error) {
                connectionLost(session);
            }
        });
    }

    private <T> void load(Request<T> request, PageResult<T> render) {
        long session = sessionVersion;
        long view = viewVersion;
        workspace.loading();
        network.execute(() -> {
            if (connection == null || connectionVersion != session || viewVersion != view) {
                return;
            }
            try {
                T data = request.run(connection);
                updateView(session, view, panel -> render.accept(panel, data));
            } catch (TcpSession.ServerError error) {
                if (error.requiresLogin()) {
                    connectionLost(session);
                } else {
                    updateView(session, view, panel -> panel.showError(error.getMessage()));
                }
            } catch (IOException error) {
                connectionLost(session);
            }
        });
    }

    private void logout() {
        long session = sessionVersion;
        network.execute(() -> {
            if (connection == null || connectionVersion != session) {
                return;
            }
            try {
                connection.logout();
            } catch (IOException error) {
            } finally {
                closeConnection();
            }
        });
        showLogin(null);
    }

    private void heartbeat() {
        if (connection == null) {
            return;
        }
        try {
            connection.ping();
        } catch (IOException error) {
            connectionLost(connectionVersion);
        }
    }

    private void connectionLost(long token) {
        closeConnection();
        showLoginIfCurrent(token, "Связь с сервером потеряна. Войдите снова.");
    }

    private void closeConnection() {
        if (connection == null) {
            return;
        }
        try {
            connection.close();
        } catch (IOException error) {
            System.getLogger(PensworkWindow.class.getName()).log(System.Logger.Level.DEBUG,
                    "Не удалось закрыть соединение", error);
        } finally {
            connection = null;
        }
    }

    private void showLoginIfCurrent(long token, String message) {
        SwingUtilities.invokeLater(() -> {
            if (isSession(token)) {
                showLogin(message);
            }
        });
    }

    private void showLogin(String message) {
        sessionVersion++;
        viewVersion++;
        workspace = null;
        saving = false;
        workspaceHost.removeAll();
        auth.reset(message);
        cards.show(root, AUTH);
    }

    private void updateView(long session, long view, Consumer<WorkspacePanel> update) {
        SwingUtilities.invokeLater(() -> {
            if (isSession(session) && viewVersion == view && workspace != null) {
                update.accept(workspace);
            }
        });
    }

    private boolean isSession(long token) {
        return !closed && sessionVersion == token;
    }

    @FunctionalInterface
    private interface Request<T> {
        T run(TcpSession client) throws IOException;
    }

    @FunctionalInterface
    private interface PageResult<T> {
        void accept(WorkspacePanel panel, T result);
    }
}
