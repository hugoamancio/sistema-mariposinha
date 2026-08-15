package br.sistema.presentation.login;

import br.sistema.application.auth.AccountLockedException;
import br.sistema.application.auth.AuthenticationException;
import br.sistema.application.auth.SessionContext;
import br.sistema.presentation.app.UiContext;
import br.sistema.presentation.component.AppButton;
import br.sistema.presentation.component.AppLabel;
import br.sistema.presentation.component.AppPasswordField;
import br.sistema.presentation.component.AppTextField;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.VBox;

import java.util.function.BiConsumer;

public class LoginController {

    @FXML
    private VBox loginCard;

    @FXML
    private AppTextField loginField;

    @FXML
    private AppPasswordField passwordField;

    @FXML
    private AppLabel errorLabel;

    @FXML
    private AppButton btnEntrar;

    private BiConsumer<SessionContext, Runnable> onLoginSuccess = (session, nav) -> {};

    @FXML
    void initialize() {
        errorLabel.setManaged(false);
        errorLabel.setVisible(false);
        loginField.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                onLogin();
            }
        });
        passwordField.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                onLogin();
            }
        });
        Platform.runLater(loginField::requestFocus);
    }

    public void setOnLoginSuccess(BiConsumer<SessionContext, Runnable> onLoginSuccess) {
        this.onLoginSuccess = onLoginSuccess != null ? onLoginSuccess : (s, n) -> {};
    }

    public void showDevHint(boolean show) {
        if (show && loginCard != null) {
            loginCard.getChildren().add(AppLabel.muted("Dev: admin / Admin@123"));
        }
    }

    @FXML
    void onLogin() {
        if (btnEntrar.isDisable()) {
            return;
        }
        String login = loginField.getText() == null ? "" : loginField.getText().trim();
        char[] password = passwordField.getText() == null
                ? new char[0]
                : passwordField.getText().toCharArray();

        errorLabel.clearError();
        btnEntrar.setDisable(true);

        Task<SessionContext> task = new Task<>() {
            @Override
            protected SessionContext call() {
                return UiContext.get().authenticationService().login(login, password.clone());
            }
        };

        task.setOnSucceeded(e -> {
            btnEntrar.setDisable(false);
            passwordField.clear();
            SessionContext session = task.getValue();
            Platform.runLater(() -> onLoginSuccess.accept(session, () -> {}));
        });

        task.setOnFailed(e -> {
            btnEntrar.setDisable(false);
            passwordField.clear();
            Throwable cause = task.getException();
            String message = resolveMessage(cause);
            Platform.runLater(() -> errorLabel.showError(message));
        });

        Thread worker = new Thread(task, "login-worker");
        worker.setDaemon(true);
        worker.start();
    }

    private static String resolveMessage(Throwable cause) {
        if (cause instanceof AccountLockedException) {
            return "Conta temporariamente bloqueada. Tente novamente mais tarde.";
        }
        if (cause instanceof AuthenticationException) {
            return "Usuário ou senha inválidos.";
        }
        return "Não foi possível entrar. Verifique a conexão com o banco.";
    }
}
