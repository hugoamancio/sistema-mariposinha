package br.sistema.presentation.shell;

import br.sistema.application.auth.SessionContext;
import br.sistema.presentation.app.UiContext;
import br.sistema.presentation.keyboard.KeyboardShortcutManager;
import br.sistema.presentation.navigation.NavRoute;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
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
    private Button btnDevolucoes;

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
    private Button btnAuditoria;

    @FXML
    private Button btnLogout;

    @FXML
    private Button btnToggleNav;

    private static final double NAV_EXPANDED = 232;
    private static final double NAV_COLLAPSED = 76;

    private final Map<NavRoute, Button> navButtons = new EnumMap<>(NavRoute.class);
    private Runnable onLogout = () -> {};
    private SessionContext session;
    private boolean adminMode;
    private boolean navCollapsed;
    private KeyboardShortcutManager shortcutManager;
    private NavRoute currentRoute = NavRoute.VENDAS;

    @FXML
    void initialize() {
        navButtons.put(NavRoute.VENDAS, btnVendas);
        navButtons.put(NavRoute.DEVOLUCOES, btnDevolucoes);
        navButtons.put(NavRoute.ESTOQUE, btnEstoque);
        navButtons.put(NavRoute.DASHBOARD, btnDashboard);
        navButtons.put(NavRoute.PRODUTOS, btnProdutos);
        navButtons.put(NavRoute.NOTAS_FISCAIS, btnNotasFiscais);
        navButtons.put(NavRoute.ETIQUETAS, btnEtiquetas);
        navButtons.put(NavRoute.CONFIGURACOES, btnConfiguracoes);
        navButtons.put(NavRoute.AUDITORIA, btnAuditoria);

        setupNavAppearance();
        btnLogout.setOnAction(e -> logout());
    }

    /** Adiciona ícones, tooltips e prepara a barra lateral recolhível. */
    private void setupNavAppearance() {
        navRail.setMinWidth(NAV_EXPANDED);
        navRail.setPrefWidth(NAV_EXPANDED);
        navRail.setMaxWidth(NAV_EXPANDED);

        navButtons.forEach((route, button) -> {
            button.setGraphic(NavIcons.forRoute(route));
            button.setGraphicTextGap(12);
            button.setContentDisplay(ContentDisplay.LEFT);
            button.setAlignment(Pos.CENTER_LEFT);
            Tooltip tip = new Tooltip(button.getText());
            tip.setShowDelay(Duration.millis(350));
            button.setTooltip(tip);
        });

        if (btnToggleNav != null) {
            btnToggleNav.setGraphic(NavIcons.menu());
            btnToggleNav.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            btnToggleNav.setAlignment(Pos.CENTER_LEFT);
            Tooltip tip = new Tooltip("Recolher / expandir menu");
            tip.setShowDelay(Duration.millis(350));
            btnToggleNav.setTooltip(tip);
        }
    }

    @FXML
    void onToggleNav() {
        navCollapsed = !navCollapsed;
        double target = navCollapsed ? NAV_COLLAPSED : NAV_EXPANDED;

        ContentDisplay display = navCollapsed ? ContentDisplay.GRAPHIC_ONLY : ContentDisplay.LEFT;
        Pos alignment = navCollapsed ? Pos.CENTER : Pos.CENTER_LEFT;
        navButtons.values().forEach(button -> {
            button.setContentDisplay(display);
            button.setAlignment(alignment);
        });
        if (btnToggleNav != null) {
            btnToggleNav.setAlignment(navCollapsed ? Pos.CENTER : Pos.CENTER_LEFT);
        }

        Timeline timeline = new Timeline(new KeyFrame(Duration.millis(200),
                new KeyValue(navRail.minWidthProperty(), target, Interpolator.EASE_BOTH),
                new KeyValue(navRail.prefWidthProperty(), target, Interpolator.EASE_BOTH),
                new KeyValue(navRail.maxWidthProperty(), target, Interpolator.EASE_BOTH)));
        timeline.play();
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
    void onNavDevolucoes() {
        selectRoute(NavRoute.DEVOLUCOES);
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
    void onNavAuditoria() {
        selectRoute(NavRoute.AUDITORIA);
    }

    public void selectRoute(NavRoute route) {
        if (!navButtons.containsKey(route) || !navButtons.get(route).isVisible()) {
            return;
        }
        currentRoute = route;
        if (route == NavRoute.PRODUTOS) {
            setContent(ProdutosViewFactory.create());
        } else if (route == NavRoute.ESTOQUE) {
            setContent(EstoqueViewFactory.create());
        } else if (route == NavRoute.VENDAS) {
            setContent(VendasViewFactory.create());
        } else if (route == NavRoute.DEVOLUCOES) {
            setContent(DevolucoesViewFactory.create());
        } else if (route == NavRoute.NOTAS_FISCAIS) {
            setContent(NotasFiscaisViewFactory.create());
        } else if (route == NavRoute.ETIQUETAS) {
            setContent(EtiquetasViewFactory.create());
        } else if (route == NavRoute.DASHBOARD) {
            setContent(DashboardViewFactory.create());
        } else if (route == NavRoute.CONFIGURACOES) {
            setContent(ConfiguracoesViewFactory.create());
        } else if (route == NavRoute.AUDITORIA) {
            setContent(AuditoriaViewFactory.create());
        } else {
            setContent(PlaceholderViewFactory.create(route, adminMode));
        }
        highlightNav(route);
    }

    /**
     * Troca o conteúdo central com uma transição de fade suave e discreta
     * (Apple HIG). Não altera nenhuma regra de negócio.
     */
    private void setContent(javafx.scene.Node view) {
        contentArea.getChildren().setAll(view);
        view.setOpacity(0);
        javafx.animation.FadeTransition fade =
                new javafx.animation.FadeTransition(javafx.util.Duration.millis(220), view);
        fade.setFromValue(0);
        fade.setToValue(1);
        fade.setInterpolator(javafx.animation.Interpolator.EASE_OUT);
        fade.play();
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
