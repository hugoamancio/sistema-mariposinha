package br.sistema.presentation.app;

import br.sistema.application.auth.SessionContext;
import br.sistema.config.AppContext;
import br.sistema.domain.model.usuario.PapelUsuario;
import br.sistema.presentation.keyboard.KeyboardShortcutManager;
import br.sistema.presentation.login.LoginController;
import br.sistema.presentation.shell.MainShellController;
import br.sistema.presentation.theme.Theme;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * JavaFX application entry (separate from {@link br.sistema.Bootstrap} CLI).
 */
public class SistemaApp extends Application {

    private static final Logger log = LoggerFactory.getLogger(SistemaApp.class);
    private static final String APP_TITLE = "Sistema Loja";
    private static final double MIN_WIDTH = 1024;
    private static final double MIN_HEIGHT = 768;

    private AppContext appContext;
    private Stage primaryStage;
    private final KeyboardShortcutManager shortcutManager = new KeyboardShortcutManager();

    @Override
    public void init() {
        try {
            appContext = AppContext.create();
            UiContext.init(appContext);
        } catch (RuntimeException e) {
            log.error("Failed to initialize application context", e);
            Platform.runLater(() -> {
                Alert alert = new Alert(Alert.AlertType.ERROR);
                alert.setTitle("Erro de inicialização");
                alert.setHeaderText("Não foi possível iniciar o sistema");
                alert.setContentText(
                        "Verifique se a pasta data/ é gravável e se as migrações foram aplicadas "
                                + "(java -jar ... --migrate).\n\n"
                                + e.getMessage());
                alert.showAndWait();
                Platform.exit();
            });
            throw e;
        }
    }

    @Override
    public void start(Stage stage) {
        this.primaryStage = stage;
        stage.setMinWidth(MIN_WIDTH);
        stage.setMinHeight(MIN_HEIGHT);
        stage.centerOnScreen();
        carregarIcones(stage);

        if (isDevShellEnabled()) {
            showMainShell(fakeDevSession());
        } else {
            showLogin();
        }
    }

    @Override
    public void stop() {
        log.info("JavaFX application shutting down");
        if (appContext != null) {
            appContext.shutdown();
        }
        UiContext.clear();
    }

    void showLogin() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/login.fxml"));
            Parent root = loader.load();
            LoginController controller = loader.getController();
            controller.setOnLoginSuccess((session, nav) -> showMainShell(session));
            boolean dev = "dev".equalsIgnoreCase(UiContext.get().getConfig().environment());
            controller.showDevHint(dev);

            Scene scene = new Scene(root, MIN_WIDTH, MIN_HEIGHT);
            Theme.applyTo(scene);
            primaryStage.setTitle(APP_TITLE + " — Login");
            primaryStage.setScene(scene);
            primaryStage.show();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load login.fxml", e);
        }
    }

    void showMainShell(SessionContext session) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/main-shell.fxml"));
            Parent root = loader.load();
            MainShellController controller = loader.getController();
            controller.bindSession(session);
            controller.setOnLogout(this::showLogin);

            Scene scene = new Scene(root, MIN_WIDTH, MIN_HEIGHT);
            Theme.applyTo(scene);
            controller.registerShortcuts(shortcutManager, scene);

            primaryStage.setTitle(APP_TITLE);
            primaryStage.setScene(scene);
            primaryStage.show();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load main-shell.fxml", e);
        }
    }

    /** Ícone do app (janela/barra de tarefas). Vários tamanhos para nitidez. */
    private void carregarIcones(Stage stage) {
        for (String path : new String[]{
                "/icons/app-icon-256.png", "/icons/app-icon-128.png", "/icons/app-icon-64.png"}) {
            var url = getClass().getResource(path);
            if (url != null) {
                try {
                    stage.getIcons().add(new javafx.scene.image.Image(url.toExternalForm()));
                } catch (RuntimeException e) {
                    log.warn("Não foi possível carregar o ícone {}: {}", path, e.getMessage());
                }
            }
        }
    }

    private static boolean isDevShellEnabled() {
        try (InputStream in = SistemaApp.class.getClassLoader().getResourceAsStream("application.properties")) {
            if (in == null) {
                return false;
            }
            Properties props = new Properties();
            props.load(in);
            return Boolean.parseBoolean(props.getProperty("sistema.ui.devShell", "false"));
        } catch (IOException e) {
            return false;
        }
    }

    private static SessionContext fakeDevSession() {
        return new SessionContext(0L, "dev", "Dev Shell", PapelUsuario.ADMINISTRADOR,
                java.time.Instant.now());
    }
}
