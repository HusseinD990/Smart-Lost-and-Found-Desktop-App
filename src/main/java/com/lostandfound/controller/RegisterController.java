package com.lostandfound.controller;

import com.lostandfound.Main;
import com.lostandfound.model.User;
import com.lostandfound.service.AuthenticationService;
import com.lostandfound.util.Session;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

/** register.fxml: creates a new user account and logs it in. */
public class RegisterController {

    @FXML private TextField fullNameField;
    @FXML private TextField usernameField;
    @FXML private TextField emailField;
    @FXML private PasswordField passwordField;
    @FXML private PasswordField confirmField;
    @FXML private Label errorLabel;

    private final AuthenticationService authService = new AuthenticationService();

    @FXML
    private void onRegister()
    {
        String fullName = fullNameField.getText().trim();
        String username = usernameField.getText().trim();
        String email = emailField.getText().trim();
        String password = passwordField.getText();

        // Validation messages shown under the form
        if (fullName.isEmpty() || username.isEmpty() || email.isEmpty() || password.isEmpty())
        {
            errorLabel.setText("Please fill in all fields.");
            return;
        }
        if (!email.contains("@"))
        {
            errorLabel.setText("Please enter a valid email.");
            return;
        }
        if (!password.equals(confirmField.getText()))
        {
            errorLabel.setText("Passwords do not match.");
            return;
        }

        try
        {
            // The service checks the rest (password length, username already taken, ...)
            User user = authService.register(username, email, fullName, password);
            Session.login(user);
            Main.showScreen("main.fxml", 1100, 720);
        }
        catch (Exception e)
        {
            errorLabel.setText(e.getMessage());
        }
    }

    @FXML
    private void onBack()
    {
        Main.showScreen("login.fxml", 420, 360);
    }
}
