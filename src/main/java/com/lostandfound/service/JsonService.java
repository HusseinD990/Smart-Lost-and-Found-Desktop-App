package com.lostandfound.service;

import com.google.gson.JsonParseException;
import com.lostandfound.json.ClaimSummaryJson;
import com.lostandfound.json.ExportFile;
import com.lostandfound.json.JsonManager;
import com.lostandfound.json.ReportJson;
import com.lostandfound.model.Category;
import com.lostandfound.model.Claim;
import com.lostandfound.model.FoundReport;
import com.lostandfound.model.ItemReport;
import com.lostandfound.model.LostReport;
import com.lostandfound.model.ReportStatus;
import com.lostandfound.model.ReportType;
import com.lostandfound.model.User;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public class JsonService {

    public static final int CURRENT_VERSION = 1;
    private static final long MAX_FILE_BYTES = 10L * 1024 * 1024;

    private final ItemReportService reportService = new ItemReportService();
    private final ClaimService claimService = new ClaimService();
    private final JsonManager jsonManager = new JsonManager();

    // ---------- Export ----------

    /** Exports the user's own reports. */
    public int exportMyReports(User actor, Path file)
    {
        return exportMyReports(actor, file, null);
    }

    /** possibleMatches maps a report id to the ids of its candidate matches (from the matching engine). */
    public int exportMyReports(User actor, Path file, Map<Integer, List<Integer>> possibleMatches)
    {
        if (actor == null)
        {
            throw new AuthorizationException("You must be logged in");
        }
        List<ItemReport> reports = reportService.getMyReports(actor);
        writeFile(file, buildFile(reports, null, possibleMatches));
        return reports.size();
    }

    /** Administrators only: every report plus claim-history summaries (no evidence). */
    public int exportAllReports(User admin, Path file)
    {
        return exportAllReports(admin, file, null);
    }

    public int exportAllReports(User admin, Path file, Map<Integer, List<Integer>> possibleMatches)
    {
        if (admin == null || !admin.isAdmin())
        {
            throw new AuthorizationException("Only administrators can export all reports");
        }
        List<ItemReport> reports = reportService.search(null, null, null, null, null, null, null, null);
        List<Claim> claims = claimService.getAllClaims(admin);
        writeFile(file, buildFile(reports, claims, possibleMatches));
        return reports.size();
    }

    // ---------- Import ----------

    /**
     * Imports reports as the logged-in user. Blocks, so run it in a background Task.
     * Records already imported stay in the database if the import is cancelled.
     */
    public ImportResult importReports(User actor, Path file, ProgressCallback progress)
    {
        if (actor == null)
        {
            throw new AuthorizationException("You must be logged in");
        }
        ProgressCallback callback = (progress == null) ? ProgressCallback.NONE : progress;

        ExportFile data = readFile(file);
        if (data.version == null)
        {
            throw new ServiceException("The file has no version number");
        }
        if (data.version != CURRENT_VERSION)
        {
            throw new ServiceException("Unsupported file version " + data.version
                                       + " (this application reads version " + CURRENT_VERSION + ")");
        }
        if (data.reports == null)
        {
            throw new ServiceException("The file has no \"reports\" list");
        }

        Map<String, Category> categories = new HashMap<>();
        for (Category c : reportService.getCategories())
        {
            categories.put(c.getName().toLowerCase(), c);
        }

        Set<String> seen = new HashSet<>();
        for (ItemReport r : reportService.getMyReports(actor))
        {
            seen.add(key(r.getReportType(), r.getTitle(), r.getEventDate()));
        }

        int total = data.reports.size();
        ImportResult result = new ImportResult(total);

        for (int i = 0; i < total; i++)
        {
            if (callback.isCancelled())
            {
                result.markCancelled();
                break;
            }
            try
            {
                importOne(actor, data.reports.get(i), categories, seen, result);
            }
            catch (ServiceException e)
            {
                result.addError("Record " + (i + 1) + ": " + e.getMessage());
            }
            callback.onProgress(i + 1, total);
        }
        return result;
    }

    private void importOne(User actor, ReportJson j, Map<String, Category> categories,
                           Set<String> seen, ImportResult result)
    {
        if (j == null)
        {
            throw new ServiceException("The record is empty");
        }

        ReportType type = parseEnum(ReportType.class, j.reportType, "reportType");
        String title = required(j.title, 120, "title");

        String categoryName = required(j.category, 60, "category");
        Category category = categories.get(categoryName.toLowerCase());
        if (category == null)
        {
            throw new ServiceException("Unknown category: " + categoryName);
        }

        String dateText = required(j.eventDate, 30, "eventDate");
        LocalDate date;
        try
        {
            date = LocalDate.parse(dateText);
        }
        catch (DateTimeParseException e)
        {
            throw new ServiceException("\"eventDate\" is not a valid date (use yyyy-MM-dd): " + dateText);
        }

        ReportStatus status = ReportStatus.OPEN;
        if (j.reportStatus != null && !j.reportStatus.isBlank())
        {
            status = parseEnum(ReportStatus.class, j.reportStatus, "reportStatus");
        }
        if (!actor.isAdmin() && (status == ReportStatus.RETURNED || status == ReportStatus.EXPIRED))
        {
            throw new ServiceException("Only administrators can import reports with status " + status);
        }

        String description = optional(j.description, 5000, "description");
        String color = optional(j.color, 40, "color");
        String brand = optional(j.brand, 60, "brand");
        String features = optional(j.distinguishingFeatures, 5000, "distinguishingFeatures");
        String location = optional(j.locationDescription, 150, "locationDescription");

        String key = key(type, title, date);
        if (seen.contains(key))
        {
            result.addDuplicate();
            return;
        }

        ItemReport report = (type == ReportType.LOST) ? new LostReport() : new FoundReport();
        report.setTitle(title);
        report.setCategoryId(category.getCategoryId());
        report.setDescription(description);
        report.setColor(color);
        report.setBrand(brand);
        report.setDistinguishingFeatures(features);
        report.setEventDate(date);
        report.setLocation(location);
        // reportId, owner, image path and createdAt from the file are ignored on purpose

        reportService.createReport(actor, report);
        if (status != ReportStatus.OPEN)
        {
            reportService.changeStatus(actor, report.getReportId(), status);
        }
        seen.add(key);
        result.addImported();
    }

    // ---------- File helpers ----------

    private ExportFile readFile(Path file)
    {
        if (file == null || !Files.isRegularFile(file))
        {
            throw new ServiceException("File not found");
        }
        try
        {
            if (Files.size(file) > MAX_FILE_BYTES)
            {
                throw new ServiceException("The file is larger than 10 MB");
            }
            ExportFile data = jsonManager.read(file);
            if (data == null)
            {
                throw new ServiceException("The file is empty");
            }
            return data;
        }
        catch (IOException e)
        {
            throw new ServiceException("Could not read the file: " + e.getMessage());
        }
        catch (JsonParseException e)
        {
            throw new ServiceException("The file is not valid JSON in the expected format");
        }
    }

    private void writeFile(Path file, ExportFile data)
    {
        if (file == null)
        {
            throw new ServiceException("No file selected");
        }
        try
        {
            jsonManager.write(file, data);
        }
        catch (IOException e)
        {
            throw new ServiceException("Could not write the file: " + e.getMessage());
        }
    }

    // ---------- Mapping helpers ----------

    private ExportFile buildFile(List<ItemReport> reports, List<Claim> claims,
                                 Map<Integer, List<Integer>> possibleMatches)
    {
        ExportFile file = new ExportFile();
        file.version = CURRENT_VERSION;
        file.exportedAt = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS).toString();
        file.reports = reports.stream().map(r -> toJson(r, possibleMatches)).collect(Collectors.toList());
        if (claims != null)
        {
            file.claimSummaries = claims.stream().map(this::toSummary).collect(Collectors.toList());
        }
        return file;
    }

    private ReportJson toJson(ItemReport r, Map<Integer, List<Integer>> possibleMatches)
    {
        ReportJson j = new ReportJson();
        j.reportId = r.getReportId();
        j.reportType = r.getReportType().name();
        j.title = r.getTitle();
        j.description = r.getDescription();
        j.category = r.getCategoryName();
        j.color = r.getColor();
        j.brand = r.getBrand();
        j.distinguishingFeatures = r.getDistinguishingFeatures();
        j.eventDate = r.getEventDate().toString();
        j.locationDescription = r.getLocation();
        j.reportStatus = r.getStatus().name();
        j.createdAt = text(r.getCreatedAt());
        if (possibleMatches != null)
        {
            j.possibleMatchIds = possibleMatches.get(r.getReportId());
        }
        return j;
    }

    private ClaimSummaryJson toSummary(Claim c)
    {
        ClaimSummaryJson s = new ClaimSummaryJson();
        s.claimId = c.getClaimId();
        s.foundReportId = c.getFoundReportId();
        s.status = c.getStatus().name();
        s.createdAt = text(c.getCreatedAt());
        s.decisionDate = text(c.getDecisionDate());
        // ownershipDetails, decisionReason, claimantId and reviewerId are never copied
        return s;
    }

    private String text(LocalDateTime time)
    {
        return time == null ? null : time.toString();
    }

    // ---------- Validation helpers ----------

    private <E extends Enum<E>> E parseEnum(Class<E> type, String value, String field)
    {
        if (value == null || value.isBlank())
        {
            throw new ServiceException("\"" + field + "\" is missing");
        }
        try
        {
            return Enum.valueOf(type, value.trim().toUpperCase());
        }
        catch (IllegalArgumentException e)
        {
            throw new ServiceException("\"" + field + "\" has an invalid value: " + value);
        }
    }

    private String optional(String value, int max, String field)
    {
        if (value == null || value.isBlank())
        {
            return null;
        }
        String clean = value.trim();
        if (clean.length() > max)
        {
            throw new ServiceException("\"" + field + "\" is longer than " + max + " characters");
        }
        return clean;
    }

    private String required(String value, int max, String field)
    {
        String clean = optional(value, max, field);
        if (clean == null)
        {
            throw new ServiceException("\"" + field + "\" is missing");
        }
        return clean;
    }

    private String key(ReportType type, String title, LocalDate date)
    {
        return type.name() + "|" + title.trim().toLowerCase() + "|" + date;
    }
}