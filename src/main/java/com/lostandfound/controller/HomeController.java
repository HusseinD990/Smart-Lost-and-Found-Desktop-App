package com.lostandfound.controller;

import com.lostandfound.util.Session;
import javafx.fxml.FXML;
import javafx.scene.control.Label;

/**
 * Home page shown right after login.
 * The real statistics and charts come later (dashboard milestone).
 */
public class HomeController {

    @FXML private Label welcomeLabel;

    @FXML
    private void initialize()
    {
        String firstName = Session.getCurrentUser().getFullName().trim().split("\\s+")[0];
        welcomeLabel.setText("Welcome back, " + firstName + "!");
    }
}
