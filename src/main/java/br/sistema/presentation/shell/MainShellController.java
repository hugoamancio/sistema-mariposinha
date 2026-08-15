package br.sistema.presentation.shell;

import br.sistema.application.auth.SessionContext;
import br.sistema.presentation.app.UiContext;
import br.sistema.presentation.keyboard.KeyboardShortcutManager;
import br.sistema.presentation.navigation.NavRoute;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.EnumMap;
import java.util.Map;
public class MainShellController {

    private static final Logger log = LoggerFactory.getLogger(MainShellController.class);

    @FXML
    private Label userLabel;

    @FXML
    private StackPane contentArea;

    @FXML
    private VBox navRail;

    @FXML
    private Button btnVendas;

    @FXML
    private Button btnEstoque;

    @FXML
    private Button btnDashboard;

    @FXML
    private Button btnProdutos;

    @FXML
    private Button btnNotasFiscais;

    @FXML
    private Button btnEtiquetas;

    @FXML
    private Button btnConfiguracoes;

    @FXML
    private Button btnUsuarios;

    @FXML
    private Button btnLogout;

    private final Map<NavRoute, Button> navButtons = new EnumMap<>(NavRoute.class);
    private Runnable onLogout = () -> {};
    private SessionContext session;
    private boolean adminMode;
    private KeyboardShortcutManager shortcutManager;
    private NavRoute currentRoute = NavRoute.VENDAS;

    @FXML
    void initialize() {
        navButtons.put(NavRoute.VENDAS, btnVendas);
        navButtons.put(NavRoute.ESTOQUE, btnEstoque);
        navButtons.put(NavRoute.DASHBOARD, btnDashboard);
        navButtons.put(NavRoute.PRODUTOS, btnProdutos);
        navButtons.put(NavRoute.NOTAS_FISCAIS, btnNotasFiscais);
        navButtons.put(NavRoute.ETIQUETAS, btnEtiquetas);
        navButtons.put(NavRoute.CONFIGURACOES, btnConfiguracoes);
        navButtons.put(NavRoute.USUARIOS, btnUsuarios);

        btnLogout.setOnAction(e -> logout());
    }

    public void bindSession(SessionContext sessionContext) {
        this.session = sessionContext;
        this.adminMode = PlaceholderViewFactory.isAdminMode(sessionContext.papel());
        userLabel.setText(sessionContext.nome() + " (" + sessionContext.papel() + ")");
        applyNavVisibility();
        selectRoute(NavRoute.VENDAS);
    }

    public void setOnLogout(Runnable onLogout) {
        this.onLogout = onLogout != null ? onLogout : () -> {};
    }

    public void registerShortcuts(KeyboardShortcutManager manager, javafx.scene.Scene scene) {
        this.shortcutManager = manager;
        manager.register(scene, new KeyCodeCombination(KeyCode.F5), () -> {
            if (session != null) {
                log.debug("Shortcut F5: refresh current view");
                refreshCurrentRoute();
            }
        }, "refresh");

        manager.register(scene, new KeyCodeCombination(KeyCode.L, KeyCombination.CONTROL_DOWN),
                this::logout, "logout");

        manager.register(scene, new KeyCodeCombination(KeyCode.DIGIT1, KeyCombination.CONTROL_DOWN),
                () -> selectRoute(NavRoute.VENDAS), "nav-vendas");

        manager.register(scene, new KeyCodeCombination(KeyCode.DIGIT2, KeyCombination.CONTROL_DOWN),
                () -> selectRoute(NavRoute.ESTOQUE), "nav-estoque");

        manager.register(scene, new KeyCodeCombination(KeyCode.DIGIT3, KeyCombination.CONTROL_DOWN), () -> {
            if (adminMode) {
                selectRoute(NavRoute.DASHBOARD);
            }
        }, "nav-dashboard");
    }

    @FXML
    void onNavVendas() {
        selectRoute(NavRoute.VENDAS);
    }

    @FXML
    void onNavEstoque() {
        selectRoute(NavRoute.ESTOQUE);
    }

    @FXML
    void onNavDashboard() {
        selectRoute(NavRoute.DASHBOARD);
    }

    @FXML
    void onNavProdutos() {
        selectRoute(NavRoute.PRODUTOS);
    }

    @FXML
    void onNavNotasFiscais() {
        selectRoute(NavRoute.NOTAS_FISCAIS);
    }

    @FXML
    void onNavEtiquetas() {
        selectRoute(NavRoute.ETIQUETAS);
    }

    @FXML
    void onNavConfiguracoes() {
        selectRoute(NavRoute.CONFIGURACOES);
    }

    @FXML
    void onNavUsuarios() {
        selectRoute(NavRoute.USUARIOS);
    }

    public void selectRoute(NavRoute route) {
        if (!navButtons.containsKey(route) || !navButtons.get(route).isVisible()) {
            return;
        }
        currentRoute = route;
        if (route == NavRoute.PRODUTOS) {
            contentArea.getChildren().setAll(ProdutosViewFactory.create());
        } else if (route == NavRoute.ESTOQUE) {
            contentArea.getChildren().setAll(EstoqueViewFactory.create());
        } else if (route == NavRoute.VENDAS) {
            contentArea.getChildren().setAll(VendasViewFactory.create());
        } else if (route == NavRoute.NOTAS_FISCAIS) {
            contentArea.getChildren().setAll(NotasFiscaisViewFactory.create());
        } else if (route == NavRoute.ETIQUETAS) {
            contentArea.getChildren().setAll(EtiquetasViewFactory.create());
        } else if (route == NavRoute.DASHBOARD) {
            contentArea.getChildren().setAll(DashboardViewFactory.create());
        } else if (route == NavRoute.CONFIGURACOES) {
            contentArea.getChildren().setAll(ConfiguracoesViewFactory.create());
        } else {
            contentArea.getChildren().setAll(PlaceholderViewFactory.create(route, adminMode));
        }
        highlightNav(route);
    }

    private void refreshCurrentRoute() {
        if (currentRoute == NavRoute.PRODUTOS) {
            Refreshable refreshable = ProdutosViewFactory.activeRefreshable();
            if (refreshable != null) {
                refreshable.refresh();
                return;
            }
        }
        if (currentRoute == NavRoute.ESTOQUE) {
            Refreshable refreshable = EstoqueViewFactory.activeRefreshable();
            if (refreshable != null) {
                refreshable.refresh();
                return;
            }
        }
        if (currentRoute == NavRoute.VENDAS) {
            Refreshable refreshable = VendasViewFactory.activeRefreshable();
            if (refreshable != null) {
                refreshable.refresh();
                return;
            }
        }
        if (currentRoute == NavRoute.NOTAS_FISCAIS) {
            Refreshable refreshable = NotasFiscaisViewFactory.activeRefreshable();
            if (refreshable != null) {
                refreshable.refresh();
                return;
            }
        }
        if (currentRoute == NavRoute.ETIQUETAS) {
            Refreshable refreshable = EtiquetasViewFactory.activeRefreshable();
            if (refreshable != null) {
                refreshable.refresh();
                return;
            }
        }
        if (currentRoute == NavRoute.DASHBOARD) {
            Refreshable refreshable = DashboardViewFactory.activeRefreshable();
            if (refreshable != null) {
                refreshable.refresh();
                return;
            }
        }
        selectRoute(currentRoute);
    }

    private void highlightNav(NavRoute active) {
        navButtons.forEach((route, button) -> {
            button.getStyleClass().remove("nav-button-active");
            if (route == active) {
                if (!button.getStyleClass().contains("nav-button-active")) {
                    button.getStyleClass().add("nav-button-active");
                }
            }
        });
    }

    private void applyNavVisibility() {
        var visible = PlaceholderViewFactory.visibleRoutes(adminMode);
        navButtons.forEach((route, button) -> {
            boolean show = visible.contains(route);
            button.setVisible(show);
            button.setManaged(show);
        });
    }

    private void logout() {
        try {
            UiContext.get().authenticationService().logout();
        } catch (RuntimeException e) {
            log.warn("Logout error: {}", e.getMessage());
        }
        if (shortcutManager != null && contentArea.getScene() != null) {
            shortcutManager.unregisterAll(contentArea.getScene());
        }
        onLogout.run();
    }
}
