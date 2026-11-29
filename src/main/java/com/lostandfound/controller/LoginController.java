package com.lostandfound.controller;

import com.lostandfound.model.User;
import com.lostandfound.service.AuthenticationService;
import com.lostandfound.util.FxUtil;
import com.lostandfound.util.Session;
import com.lostandfound.view.SceneManager;
import com.lostandfound.view.View;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;

public class LoginController {

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;
    @FXML private Button loginButton;
    @FXML private ProgressIndicator spinner;

    private final AuthenticationService authService = new AuthenticationService();

    /** Called automatically by FXMLLoader after the @FXML fields are filled. */
    @FXML
    private void initialize()
    {
        hideError();
        spinner.setVisible(false);
        spinner.setManaged(false); // hidden spinner takes no space
        // Pressing Enter in the password field logs in
        passwordField.setOnAction(e -> onLogin());
    }

    @FXML
    private void onLogin()
    {
        String username = usernameField.getText();
        String password = passwordField.getText();

        if (FxUtil.isBlank(username) || FxUtil.isBlank(password))
        {
            showError("Please enter your username and password.");
            return;
        }

        setLoading(true);
        // The database call runs in the background so the window doesn't freeze
        FxUtil.runInBackground(
                () -> authService.login(username, password),
                this::onLoginSuccess,
                error -> {
                    setLoading(false);
                    showError(FxUtil.friendlyMessage(error));
                });
    }

    private void onLoginSuccess(User user)
    {
        Session.login(user);
        SceneManager.show(View.MAIN);
    }

    @FXML
    private void goToRegister()
    {
        SceneManager.show(View.REGISTER);
    }

    private void setLoading(boolean loading)
    {
        loginButton.setDisable(loading);
        spinner.setVisible(loading);
        spinner.setManaged(loading);
        if (loading)
        {
            hideError();
        }
    }

    private void showError(String message)
    {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }

    private void hideError()
    {
        errorLabel.setVisible(false);
        errorLabel.setManaged(false); // takes no space when hidden
    }
}
