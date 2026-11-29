package com.lostandfound.controller;

import com.lostandfound.model.User;
import com.lostandfound.util.Session;
import com.lostandfound.view.SceneManager;
import com.lostandfound.view.View;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * The main window after login: a sidebar on the left and a content area on the right.
 * Each sidebar button loads a page into the content area.
 *
 * Other controllers navigate through MainController.get(), for example
 * MainController.get().openReportDetail(id).
 */
public class MainController {

    private static MainController instance;

    @FXML private Label userNameLabel;
    @FXML private Label userRoleLabel;
    @FXML private StackPane contentArea;

    @FXML private Button dashboardButton;
    @FXML private Button reportLostButton;
    @FXML private Button reportFoundButton;
    @FXML private Button browseButton;
    @FXML private Button claimsButton;
    @FXML private Button notificationsButton;
    @FXML private Button reviewClaimsButton;

    private List<Button> navButtons;

    public static MainController get()
    {
        return instance;
    }

    @FXML
    private void initialize()
    {
        instance = this;

        User user = Session.getCurrentUser();
        userNameLabel.setText(user.getFullName());
        userRoleLabel.setText(user.isAdmin() ? "Administrator" : "Member");

        // Only admins see the claim-review page
        reviewClaimsButton.setVisible(user.isAdmin());
        reviewClaimsButton.setManaged(user.isAdmin());

        navButtons = List.of(dashboardButton, reportLostButton, reportFoundButton,
                browseButton, claimsButton, notificationsButton, reviewClaimsButton);

        showDashboard();
    }

    // ---- Sidebar buttons -------------------------------------------------

    @FXML
    public void showDashboard()
    {
        setActive(dashboardButton);
        showPage("/fxml/home.fxml");
    }

    @FXML
    public void showReportLost()
    {
        setActive(reportLostButton);
        showPlaceholder("Report a Lost Item");
    }

    @FXML
    public void showReportFound()
    {
        setActive(reportFoundButton);
        showPlaceholder("Report a Found Item");
    }

    @FXML
    public void showBrowse()
    {
        setActive(browseButton);
        showPlaceholder("Browse Reports");
    }

    @FXML
    public void showClaims()
    {
        setActive(claimsButton);
        showPlaceholder("My Claims");
    }

    @FXML
    public void showNotifications()
    {
        setActive(notificationsButton);
        showPlaceholder("Notifications");
    }

    @FXML
    public void showReviewClaims()
    {
        setActive(reviewClaimsButton);
        showPlaceholder("Review Claims");
    }

    @FXML
    private void onLogout()
    {
        Session.logout();
        instance = null;
        SceneManager.show(View.LOGIN);
    }

    // ---- Helpers ---------------------------------------------------------

    /** Loads an FXML page into the content area and returns its controller. */
    protected <C> C showPage(String fxmlPath)
    {
        SceneManager.Loaded<C> page = SceneManager.load(fxmlPath);
        setContent(page.root());
        return page.controller();
    }

    private void setContent(Node page)
    {
        contentArea.getChildren().setAll(page);
    }

    /** Highlights the given sidebar button (null clears the highlight). */
    private void setActive(Button active)
    {
        for (Button b : navButtons)
        {
            b.getStyleClass().remove("active");
        }
        if (active != null)
        {
            active.getStyleClass().add("active");
        }
    }

    /** Temporary page for screens that are not built yet. */
    private void showPlaceholder(String title)
    {
        Label heading = new Label(title);
        heading.getStyleClass().add("page-title");

        Label note = new Label("This screen is coming next.");
        note.getStyleClass().add("muted");

        VBox box = new VBox(8, heading, note);
        box.setAlignment(Pos.TOP_LEFT);
        box.getStyleClass().add("page");
        setContent(box);
    }
}
