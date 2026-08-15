package br.sistema.presentation.shell;

import br.sistema.domain.model.usuario.PapelUsuario;
import br.sistema.presentation.component.AppLabel;
import br.sistema.presentation.navigation.NavRoute;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.layout.VBox;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

public final class PlaceholderViewFactory {

    private PlaceholderViewFactory() {
    }

    public static VBox create(NavRoute route) {
        return create(route, false);
    }

    public static VBox create(NavRoute route, boolean adminMode) {
        VBox box = new VBox(8);
        box.setAlignment(Pos.TOP_LEFT);
        box.setPadding(new Insets(8));
        box.getChildren().addAll(
                AppLabel.title(route.iconName() + " " + route.label()),
                AppLabel.muted("Em breve — Phase " + route.comingPhase())
        );
        return box;
    }

    public static Set<NavRoute> visibleRoutes(boolean adminMode) {
        if (adminMode) {
            return EnumSet.allOf(NavRoute.class);
        }
        return Arrays.stream(NavRoute.values())
                .filter(r -> r != NavRoute.DASHBOARD && r != NavRoute.USUARIOS)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(NavRoute.class)));
    }

    public static boolean isAdminMode(PapelUsuario papel) {
        return papel == PapelUsuario.ADMINISTRADOR;
    }
}
