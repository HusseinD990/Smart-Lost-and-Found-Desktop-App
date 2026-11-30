package com.lostandfound.controller;

import com.lostandfound.Main;
import com.lostandfound.matching.MatchingService;
import com.lostandfound.model.Category;
import com.lostandfound.model.FoundReport;
import com.lostandfound.model.ItemReport;
import com.lostandfound.model.LostReport;
import com.lostandfound.model.ReportType;
import com.lostandfound.service.ItemReportService;
import com.lostandfound.util.Alerts;
import com.lostandfound.util.ImageUtil;
import com.lostandfound.util.Session;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Path;
import java.time.LocalDate;

/**
 * report_form.fxml: create a lost or found report, or edit an existing one.
 */
public class ReportFormController {

    @FXML private Label formTitle;
    @FXML private ComboBox<ReportType> typeBox;
    @FXML private TextField titleField;
    @FXML private ComboBox<Category> categoryBox;
    @FXML private DatePicker datePicker;
    @FXML private TextField colorField;
    @FXML private TextField brandField;
    @FXML private TextField locationField;
    @FXML private TextArea descriptionArea;
    @FXML private TextArea featuresArea;
    @FXML private Label errorLabel;
    @FXML private ImageView photoView;

    private final ItemReportService reportService = new ItemReportService();
    private final MatchingService matchingService = new MatchingService();

    private ItemReport editing;      // null = creating a new report
    private File newPhoto;           // photo picked in this form (not saved yet)
    private String savedPhotoPath;   // photo already stored on the report being edited

    @FXML
    private void initialize()
    {
        typeBox.getItems().addAll(ReportType.LOST, ReportType.FOUND);
        onClear();
    }

    /** Called by MainController when the tab is opened. */
    public void refresh()
    {
        if (categoryBox.getItems().isEmpty())
        {
            categoryBox.getItems().addAll(reportService.getCategories());
        }
    }

    /** Fills the form with an existing report so it can be edited. */
    public void edit(ItemReport r)
    {
        refresh();
        editing = r;
        formTitle.setText("Edit report #" + r.getReportId());
        typeBox.setValue(r.getReportType());
        typeBox.setDisable(true);            // a lost report can't become a found report
        titleField.setText(r.getTitle());
        datePicker.setValue(r.getEventDate());
        colorField.setText(r.getColor());
        brandField.setText(r.getBrand());
        locationField.setText(r.getLocation());
        descriptionArea.setText(r.getDescription());
        featuresArea.setText(r.getDistinguishingFeatures());
        for (Category c : categoryBox.getItems())
        {
            if (c.getCategoryId() == r.getCategoryId())
            {
                categoryBox.setValue(c);
            }
        }
        savedPhotoPath = r.getImagePath();
        newPhoto = null;
        Path photo = ImageUtil.resolve(savedPhotoPath);
        photoView.setImage(photo == null ? null : new Image(photo.toUri().toString(), 540, 400, true, true, true));
    }

    // ---------- Photo ----------

    @FXML
    private void onChoosePhoto()
    {
        FileChooser chooser = new FileChooser();
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Images", "*.jpg", "*.jpeg", "*.png", "*.gif"));
        File file = chooser.showOpenDialog(Main.getStage());
        if (file != null)
        {
            newPhoto = file;
            photoView.setImage(new Image(file.toURI().toString(), 540, 400, true, true, true));   // preview
        }
    }

    @FXML
    private void onRemovePhoto()
    {
        newPhoto = null;
        savedPhotoPath = null;
        photoView.setImage(null);
    }

    // ---------- Save ----------

    @FXML
    private void onSave()
    {
        // Required fields
        if (typeBox.getValue() == null || titleField.getText().isBlank()
                || categoryBox.getValue() == null || datePicker.getValue() == null)
        {
            errorLabel.setText("Type, title, category and date are required.");
            return;
        }
        if (datePicker.getValue().isAfter(LocalDate.now()))
        {
            errorLabel.setText("The date cannot be in the future.");
            return;
        }

        // LostReport and FoundReport are both ItemReports (inheritance)
        ItemReport r = (typeBox.getValue() == ReportType.LOST) ? new LostReport() : new FoundReport();
        if (editing != null)
        {
            r.setReportId(editing.getReportId());
        }
        r.setTitle(titleField.getText().trim());
        r.setCategoryId(categoryBox.getValue().getCategoryId());
        r.setEventDate(datePicker.getValue());
        r.setColor(colorField.getText());
        r.setBrand(brandField.getText());
        r.setLocation(locationField.getText());
        r.setDescription(descriptionArea.getText());
        r.setDistinguishingFeatures(featuresArea.getText());
        r.setImagePath(savedPhotoPath);

        try
        {
            if (newPhoto != null)
            {
                // Checks the image and copies it into uploads/ (Student 1's ImageUtil)
                r.setImagePath(ImageUtil.saveImage(newPhoto.toPath()));
            }

            ItemReport saved = (editing == null)
                    ? reportService.createReport(Session.getCurrentUser(), r)
                    : reportService.updateReport(Session.getCurrentUser(), r);

            // A new found item may be someone's lost item: notify the likely owners
            if (saved.getReportType() == ReportType.FOUND)
            {
                matchingService.notifyPossibleOwners(saved);
            }

            Alerts.info(editing == null ? "Report saved." : "Changes saved.");
            onClear();
        }
        catch (Exception e)
        {
            errorLabel.setText(e.getMessage());
        }
    }

    @FXML
    private void onClear()
    {
        editing = null;
        newPhoto = null;
        savedPhotoPath = null;
        formTitle.setText("New report");
        typeBox.setDisable(false);
        typeBox.setValue(null);
        titleField.clear();
        categoryBox.setValue(null);
        datePicker.setValue(LocalDate.now());
        colorField.clear();
        brandField.clear();
        locationField.clear();
        descriptionArea.clear();
        featuresArea.clear();
        errorLabel.setText("");
        photoView.setImage(null);
    }
}
