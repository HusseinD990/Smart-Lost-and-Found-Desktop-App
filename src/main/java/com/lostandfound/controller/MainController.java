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

import com.lostandfound.model.ItemReport;
import com.lostandfound.model.ReportType;
import com.lostandfound.util.FxUtil;

import java.util.ArrayDeque;
import java.util.Deque;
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

    // Simple back-navigation: each entry re-opens a page
    private final Deque<Runnable> history = new ArrayDeque<>();
    private Runnable currentPage;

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
        openTopLevel(dashboardButton, () -> showPage("/fxml/home.fxml"));
    }

    @FXML
    public void showReportLost()
    {
        openTopLevel(reportLostButton, () -> openReportForm(ReportType.LOST, null));
    }

    @FXML
    public void showReportFound()
    {
        openTopLevel(reportFoundButton, () -> openReportForm(ReportType.FOUND, null));
    }

    @FXML
    public void showBrowse()
    {
        openTopLevel(browseButton, () -> showPage("/fxml/browse.fxml"));
    }

    @FXML
    public void showClaims()
    {
        openTopLevel(claimsButton, () -> showPlaceholder("My Claims"));
    }

    @FXML
    public void showNotifications()
    {
        openTopLevel(notificationsButton, () -> showPlaceholder("Notifications"));
    }

    @FXML
    public void showReviewClaims()
    {
        openTopLevel(reviewClaimsButton, () -> showPlaceholder("Review Claims"));
    }

    @FXML
    private void onLogout()
    {
        Session.logout();
        instance = null;
        SceneManager.show(View.LOGIN);
    }

    // ---- Pages opened from other pages -----------------------------------

    /** Opens the report form to edit an existing report. */
    public void openEditReport(ItemReport report)
    {
        setActive(null);
        navigate(() -> openReportForm(report.getReportType(), report));
    }

    /** Opens the full view of one report. */
    public void openReportDetail(int reportId)
    {
        setActive(null);
        navigate(() -> {
            ReportDetailController detail = showPage("/fxml/report_detail.fxml");
            detail.init(reportId);
        });
    }

    /** Browse page with "Only my reports" ticked. */
    public void showMyReports()
    {
        openTopLevel(browseButton, () -> {
            BrowseController browse = showPage("/fxml/browse.fxml");
            browse.showOnlyMine();
        });
    }

    /** Called by the report form after a successful save. */
    public void onReportSaved(ItemReport report, boolean created)
    {
        if (created)
        {
            FxUtil.showInfo("Your report was submitted.");
            // Start a fresh history so "Back" doesn't return to the filled-in form
            history.clear();
            currentPage = null;
            openReportDetail(report.getReportId());
        }
        else
        {
            // Leave the form and reload the page we came from (the report details)
            goBack();
        }
    }

    /** Goes back to the previous page (the dashboard if there is none). */
    public void goBack()
    {
        if (history.isEmpty())
        {
            showDashboard();
            return;
        }
        currentPage = history.pop();
        currentPage.run();
    }

    // ---- Helpers ---------------------------------------------------------

    private void openReportForm(ReportType type, ItemReport existing)
    {
        ReportFormController form = showPage("/fxml/report_form.fxml");
        form.init(type, existing);
    }

    /** Sidebar pages start a fresh history. */
    private void openTopLevel(Button navButton, Runnable open)
    {
        history.clear();
        currentPage = null;
        setActive(navButton);
        navigate(open);
    }

    /** Opens a page and remembers the current one for goBack(). */
    private void navigate(Runnable open)
    {
        if (currentPage != null)
        {
            history.push(currentPage);
        }
        currentPage = open;
        open.run();
    }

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
