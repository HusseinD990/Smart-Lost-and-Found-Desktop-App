package com.lostandfound.controller;

import com.lostandfound.model.Category;
import com.lostandfound.model.FoundReport;
import com.lostandfound.model.ItemReport;
import com.lostandfound.model.LostReport;
import com.lostandfound.model.ReportType;
import com.lostandfound.service.ItemReportService;
import com.lostandfound.util.FxUtil;
import com.lostandfound.util.ImagePreview;
import com.lostandfound.util.ImageUtil;
import com.lostandfound.util.Session;
import com.lostandfound.view.SceneManager;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.stage.FileChooser;

import java.io.File;
import java.time.LocalDate;
import java.util.List;

/**
 * One form for four cases: create or edit, a lost or a found report.
 * MainController calls init(...) right after loading report_form.fxml.
 */
public class ReportFormController {

    @FXML private Label titleLabel;
    @FXML private Label subtitleLabel;
    @FXML private TextField itemTitleField;
    @FXML private ComboBox<Category> categoryBox;
    @FXML private Label dateLabel;
    @FXML private DatePicker datePicker;
    @FXML private TextField colorField;
    @FXML private TextField brandField;
    @FXML private TextField locationField;
    @FXML private TextArea descriptionArea;
    @FXML private TextArea featuresArea;
    @FXML private ImageView imagePreview;
    @FXML private Label noImageLabel;
    @FXML private Button removeImageButton;
    @FXML private Label errorLabel;
    @FXML private ProgressIndicator spinner;
    @FXML private Button saveButton;

    private final ItemReportService reportService = new ItemReportService();

    private ReportType type;
    private ItemReport existing;      // null when creating a new report
    private File newImageFile;        // picked in this form, not copied yet
    private String currentImagePath;  // the picture already saved on the report

    @FXML
    private void initialize()
    {
        hideError();
        setLoading(false);
        showPreview(null);

        // Same limits as the database columns
        FxUtil.limitLength(itemTitleField, 120);
        FxUtil.limitLength(colorField, 40);
        FxUtil.limitLength(brandField, 60);
        FxUtil.limitLength(locationField, 150);

        // A lost or found date can't be in the future
        datePicker.setDayCellFactory(picker -> new DateCell() {
            @Override
            public void updateItem(LocalDate date, boolean empty)
            {
                super.updateItem(date, empty);
                setDisable(empty || date.isAfter(LocalDate.now()));
            }
        });
        datePicker.setValue(LocalDate.now());
        datePicker.setEditable(false);

        loadCategories();
    }

    /**
     * @param type     LOST or FOUND
     * @param existing the report to edit, or null to create a new one
     */
    public void init(ReportType type, ItemReport existing)
    {
        this.type = type;
        this.existing = existing;

        boolean lost = type == ReportType.LOST;
        ItemReport sample = lost ? new LostReport() : new FoundReport();
        dateLabel.setText(sample.getDateLabel() + " *");

        if (existing == null)
        {
            titleLabel.setText(lost ? "Report a Lost Item" : "Report a Found Item");
            subtitleLabel.setText(lost
                    ? "Describe what you lost. The more details you give, the better the matching works."
                    : "Describe what you found so the owner can recognise it. Keep secret details (like what's inside a wallet) out, they help verify claims.");
            saveButton.setText("Submit report");
        }
        else
        {
            titleLabel.setText("Edit report");
            subtitleLabel.setText("Update the details of \"" + existing.getTitle() + "\".");
            saveButton.setText("Save changes");
            fillForm(existing);
        }
    }

    private void fillForm(ItemReport r)
    {
        itemTitleField.setText(r.getTitle());
        datePicker.setValue(r.getEventDate());
        colorField.setText(r.getColor());
        brandField.setText(r.getBrand());
        locationField.setText(r.getLocation());
        descriptionArea.setText(r.getDescription());
        featuresArea.setText(r.getDistinguishingFeatures());
        selectCategory(r.getCategoryId());

        currentImagePath = r.getImagePath();
        showPreview(ImagePreview.load(currentImagePath, 500, 420));
    }

    // ---- Categories ------------------------------------------------------

    private void loadCategories()
    {
        FxUtil.runInBackground(reportService::getCategories, (List<Category> categories) -> {
            categoryBox.getItems().setAll(categories);
            if (existing != null)
            {
                selectCategory(existing.getCategoryId());
            }
        }, error -> showError(FxUtil.friendlyMessage(error)));
    }

    private void selectCategory(int categoryId)
    {
        for (Category c : categoryBox.getItems())
        {
            if (c.getCategoryId() == categoryId)
            {
                categoryBox.getSelectionModel().select(c);
                return;
            }
        }
    }

    // ---- Photo -----------------------------------------------------------

    @FXML
    private void onChooseImage()
    {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Choose a photo of the item");
        chooser.getExtensionFilters().add(ImagePreview.imageFilter());
        File file = chooser.showOpenDialog(SceneManager.getStage());
        if (file == null)
        {
            return; // user cancelled
        }

        String problem = ImagePreview.quickCheck(file);
        if (problem != null)
        {
            showError(problem);
            return;
        }
        hideError();
        newImageFile = file;
        showPreview(ImagePreview.loadPicked(file, 500, 420));
    }

    @FXML
    private void onRemoveImage()
    {
        newImageFile = null;
        currentImagePath = null;
        showPreview(null);
    }

    private void showPreview(Image image)
    {
        imagePreview.setImage(image);
        noImageLabel.setVisible(image == null);
        removeImageButton.setDisable(image == null);
    }

    // ---- Save ------------------------------------------------------------

    @FXML
    private void onSave()
    {
        String problem = validateForm();
        if (problem != null)
        {
            showError(problem);
            return;
        }

        ItemReport report = buildReport();
        File imageToCopy = newImageFile;
        setLoading(true);

        FxUtil.runInBackground(() -> {
            // Validating and copying the picture into uploads/ is file I/O, so it also happens off the UI thread
            if (imageToCopy != null)
            {
                report.setImagePath(ImageUtil.saveImage(imageToCopy.toPath()));
            }
            return existing == null
                    ? reportService.createReport(Session.getCurrentUser(), report)
                    : reportService.updateReport(Session.getCurrentUser(), report);
        }, this::onSaved, error -> {
            setLoading(false);
            showError(FxUtil.friendlyMessage(error));
        });
    }

    private void onSaved(ItemReport saved)
    {
        MainController.get().onReportSaved(saved, existing == null);
    }

    /** Returns an error message, or null if the form is fine. */
    private String validateForm()
    {
        if (FxUtil.isBlank(itemTitleField.getText()))
        {
            itemTitleField.requestFocus();
            return "Please give the item a title.";
        }
        if (categoryBox.getValue() == null)
        {
            categoryBox.requestFocus();
            return "Please choose a category.";
        }
        if (datePicker.getValue() == null)
        {
            return "Please choose the date.";
        }
        if (datePicker.getValue().isAfter(LocalDate.now()))
        {
            return "The date cannot be in the future.";
        }
        return null;
    }

    private ItemReport buildReport()
    {
        ItemReport r = type == ReportType.LOST ? new LostReport() : new FoundReport();
        if (existing != null)
        {
            r.setReportId(existing.getReportId());
        }
        r.setTitle(itemTitleField.getText().trim());
        r.setCategoryId(categoryBox.getValue().getCategoryId());
        r.setEventDate(datePicker.getValue());
        r.setColor(FxUtil.clean(colorField.getText()));
        r.setBrand(FxUtil.clean(brandField.getText()));
        r.setLocation(FxUtil.clean(locationField.getText()));
        r.setDescription(FxUtil.clean(descriptionArea.getText()));
        r.setDistinguishingFeatures(FxUtil.clean(featuresArea.getText()));
        r.setImagePath(currentImagePath); // replaced in onSave if a new photo was picked
        return r;
    }

    @FXML
    private void onCancel()
    {
        MainController.get().goBack();
    }

    // ---- UI state --------------------------------------------------------

    private void setLoading(boolean loading)
    {
        saveButton.setDisable(loading);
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
