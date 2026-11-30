package com.lostandfound.controller;

import com.lostandfound.Main;
import com.lostandfound.model.User;
import com.lostandfound.service.AuthenticationService;
import com.lostandfound.util.Session;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

/** login.fxml: checks the username and password, then opens the main window. */
public class LoginController {

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;

    private final AuthenticationService authService = new AuthenticationService();

    @FXML
    private void onLogin()
    {
        String username = usernameField.getText().trim();
        String password = passwordField.getText();

        // Validation in the UI: both fields are required
        if (username.isEmpty() || password.isEmpty())
        {
            errorLabel.setText("Please enter your username and password.");
            return;
        }

        try
        {
            User user = authService.login(username, password);   // checks the BCrypt hash
            Session.login(user);                                  // remember who is logged in
            Main.showScreen("main.fxml", 1100, 720);
        }
        catch (Exception e)
        {
            errorLabel.setText(e.getMessage());                   // e.g. "Invalid username or password"
        }
    }

    @FXML
    private void onGoToRegister()
    {
        Main.showScreen("register.fxml", 420, 460);
    }
}
