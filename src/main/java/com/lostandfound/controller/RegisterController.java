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

public class RegisterController {

    /** Same rule as AuthenticationService, checked here too for instant feedback. */
    private static final int MIN_PASSWORD_LENGTH = 8;

    @FXML private TextField fullNameField;
    @FXML private TextField usernameField;
    @FXML private TextField emailField;
    @FXML private PasswordField passwordField;
    @FXML private PasswordField confirmPasswordField;
    @FXML private Label errorLabel;
    @FXML private Button registerButton;
    @FXML private ProgressIndicator spinner;

    private final AuthenticationService authService = new AuthenticationService();

    @FXML
    private void initialize()
    {
        hideError();
        spinner.setVisible(false);
        spinner.setManaged(false); // hidden spinner takes no space
        confirmPasswordField.setOnAction(e -> onRegister());
    }

    @FXML
    private void onRegister()
    {
        String fullName = fullNameField.getText();
        String username = usernameField.getText();
        String email = emailField.getText();
        String password = passwordField.getText();
        String confirm = confirmPasswordField.getText();

        // Quick checks in the UI first, so the user gets instant feedback
        String problem = validate(fullName, username, email, password, confirm);
        if (problem != null)
        {
            showError(problem);
            return;
        }

        setLoading(true);
        FxUtil.runInBackground(
                () -> authService.register(username.trim(), email.trim(), fullName.trim(), password),
                this::onRegisterSuccess,
                error -> {
                    setLoading(false);
                    showError(FxUtil.friendlyMessage(error));
                });
    }

    /** Returns an error message, or null if everything is fine. */
    private String validate(String fullName, String username, String email, String password, String confirm)
    {
        if (FxUtil.isBlank(fullName) || FxUtil.isBlank(username) || FxUtil.isBlank(email)
                || FxUtil.isBlank(password) || FxUtil.isBlank(confirm))
        {
            return "Please fill in all fields.";
        }
        if (username.trim().length() < 3)
        {
            return "Username must be at least 3 characters.";
        }
        if (!email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"))
        {
            return "Please enter a valid email address.";
        }
        if (password.length() < MIN_PASSWORD_LENGTH)
        {
            return "Password must be at least " + MIN_PASSWORD_LENGTH + " characters.";
        }
        if (!password.equals(confirm))
        {
            return "Passwords do not match.";
        }
        return null;
    }

    private void onRegisterSuccess(User user)
    {
        // Log the new user in straight away
        Session.login(user);
        SceneManager.show(View.MAIN);
    }

    @FXML
    private void goToLogin()
    {
        SceneManager.show(View.LOGIN);
    }

    private void setLoading(boolean loading)
    {
        registerButton.setDisable(loading);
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
        errorLabel.setManaged(false);
    }
}
