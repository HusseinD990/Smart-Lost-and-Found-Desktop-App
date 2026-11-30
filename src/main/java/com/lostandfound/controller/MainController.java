package com.lostandfound.controller;

import com.lostandfound.Main;
import com.lostandfound.model.ItemReport;
import com.lostandfound.util.Session;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TabPane;

/**
 * main.fxml: the top bar and the tabs.
 *
 * Navigation rule: every time a tab is opened, its data is reloaded from the database,
 * so each screen always shows the latest information.
 */
public class MainController {

    private static MainController instance;   // lets other screens switch tabs

    @FXML private Label userLabel;
    @FXML private TabPane tabs;

    // FXML fills these in from the fx:include elements (fx:id + "Controller")
    @FXML private DashboardController dashboardController;
    @FXML private ReportsController reportsController;
    @FXML private ReportFormController reportFormController;
    @FXML private MatchesController matchesController;
    @FXML private ClaimsController claimsController;
    @FXML private NotificationsController notificationsController;

    @FXML
    private void initialize()
    {
        instance = this;
        userLabel.setText(Session.getCurrentUser().getFullName()
                + (Session.isAdmin() ? " (administrator)" : ""));

        // Reload a tab's data whenever the user opens it
        tabs.getSelectionModel().selectedIndexProperty().addListener((obs, oldIndex, newIndex) -> refreshTab(newIndex.intValue()));
        refreshTab(0);
    }

    private void refreshTab(int index)
    {
        switch (index)
        {
            case 0 -> dashboardController.refresh();
            case 1 -> reportsController.refresh();
            case 2 -> reportFormController.refresh();
            case 3 -> matchesController.refresh();
            case 4 -> claimsController.refresh();
            case 5 -> notificationsController.refresh();
        }
    }

    /** Called from the Reports tab: open the form tab with this report loaded for editing. */
    public static void editReport(ItemReport report)
    {
        instance.tabs.getSelectionModel().select(2);
        instance.reportFormController.edit(report);
    }

    /** Called from the Reports tab: open the Matches tab for one lost report. */
    public static void showMatchesFor(ItemReport lostReport)
    {
        instance.tabs.getSelectionModel().select(3);
        instance.matchesController.select(lostReport);
    }

    @FXML
    private void onLogout()
    {
        Session.logout();
        Main.showScreen("login.fxml", 420, 360);
    }
}
