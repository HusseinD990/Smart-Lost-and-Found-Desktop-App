package com.lostandfound.util;

import com.lostandfound.dao.DataAccessException;
import com.lostandfound.dao.DatabaseConnection;
import com.lostandfound.dao.UserDAO;
import com.lostandfound.model.*;
import com.lostandfound.service.*;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;

/** Fills the database with synthetic demo data. Run once after loading schema.sql and sample_data.sql. */
public class DemoDataSeeder {

    private static final String DEMO_PASSWORD = "Demo12345";
    private static final String ADMIN_PASSWORD = "Admin12345";   // only used if no admin exists yet

    private static final UserDAO users = new UserDAO();
    private static final AuthenticationService auth = new AuthenticationService();
    private static final ItemReportService reports = new ItemReportService();
    private static final ClaimService claims = new ClaimService();
    private static final NotificationService notifications = new NotificationService();

    public static void main(String[] args)
    {
        if (users.findByUsername("sara").isPresent())
        {
            System.out.println("Demo data already exists. Nothing to do.");
            return;
        }

        User admin = users.findByUsername("admin").orElseGet(DemoDataSeeder::createAdmin);
        User sara = auth.register("sara", "sara@demo.local", "Sara Haddad", DEMO_PASSWORD);
        User omar = auth.register("omar", "omar@demo.local", "Omar Khoury", DEMO_PASSWORD);
        User lina = auth.register("lina", "lina@demo.local", "Lina Mansour", DEMO_PASSWORD);

        int electronics = categoryId("Electronic Devices");
        int personal = categoryId("Personal Belongings");
        int accessories = categoryId("Documents and Accessories");

        // Pair 1: strong match (same category, color, brand, place, close dates)
        report(ReportType.LOST, sara, electronics, "Black wireless headphones",
               "Over-ear headphones with a black carrying case", "Black", "Sony",
               "Small scratch on the left earcup", "University library", 4);
        ItemReport headphones = report(ReportType.FOUND, omar, electronics, "Black headphones",
               "Found on a study table", "Black", "Sony", "Blue zipper on the case", "University library", 3);

        // Pair 2: partial match (same category and color, no brand, different place)
        report(ReportType.LOST, omar, personal, "Brown leather wallet",
               "Brown wallet with several card slots", "Brown", "Fossil", "Initials O.K. inside", "Cafeteria", 6);
        ItemReport wallet = report(ReportType.FOUND, lina, personal, "Dark brown wallet",
               "Found on a bench", "Brown", null, null, "Student center", 5);

        // Pair 3: unsuccessful match (different category, color and place)
        report(ReportType.LOST, lina, accessories, "Silver wristwatch",
               "Metal watch with a cracked strap", "Silver", "Casio", "Cracked strap", "Gym", 8);
        ItemReport backpack = report(ReportType.FOUND, sara, personal, "Blue backpack",
               "Left next to the lockers", "Blue", "Nike", "Keychain with a small football", "Gym", 7);

        // Items for the claim workflow
        report(ReportType.LOST, sara, personal, "House keys with red tag",
               "Ring with three keys", "Silver", null, "Red plastic tag", "Parking lot", 10);
        ItemReport keys = report(ReportType.FOUND, omar, personal, "Keys with a red tag",
               "Found on the ground", "Silver", null, "Red plastic tag", "Parking entrance", 9);
        ItemReport umbrella = report(ReportType.FOUND, lina, personal, "Black umbrella",
               "Folding umbrella", "Black", null, "Wooden handle", "Library entrance", 2);
        ItemReport scarf = report(ReportType.FOUND, lina, accessories, "Grey wool scarf",
               "Found in a lecture hall", "Grey", null, null, "Lecture hall B", 14);

        // Claims in every state
        Claim underReview = claims.submitClaim(omar, wallet.getReportId(),
               "Initials O.K. stitched inside and a library card in the left slot");
        claims.startReview(admin, underReview.getClaimId());

        Claim rejected = claims.submitClaim(lina, backpack.getReportId(),
               "It has a physics notebook and a red water bottle inside");
        claims.startReview(admin, rejected.getClaimId());
        claims.reject(admin, rejected.getClaimId(), "The contents described do not match what was found");

        Claim returned = claims.submitClaim(sara, keys.getReportId(),
               "Three keys on a ring with a red plastic tag");
        claims.startReview(admin, returned.getClaimId());
        claims.approve(admin, returned.getClaimId(), "Described the ring and the tag correctly");
        claims.markReturned(admin, returned.getClaimId());

        claims.submitClaim(omar, umbrella.getReportId(),
               "Black folding umbrella with a wooden handle and a torn tip");   // stays PENDING

        // An expired report (administrators only)
        reports.changeStatus(admin, scarf.getReportId(), ReportStatus.EXPIRED);

        // Possible-match notifications
        notifications.notifyPossibleMatch(sara.getUserId(),
               "A found item may match your lost report: Black wireless headphones", headphones.getReportId());
        notifications.notifyPossibleMatch(omar.getUserId(),
               "A found item may match your lost report: Brown leather wallet", wallet.getReportId());

        System.out.println("Demo data created.");
        System.out.println("Demo users: sara, omar, lina   password: " + DEMO_PASSWORD);
        System.out.println("Administrator: admin (password: " + ADMIN_PASSWORD
                           + " if it was created by this seeder, otherwise your own)");
    }

    private static User createAdmin()
    {
        User a = auth.register("admin", "admin@lostfound.local", "Administrator", ADMIN_PASSWORD);
        a.setRole(Role.ADMIN);
        users.update(a);
        return a;
    }

    private static int categoryId(String name)
    {
        for (Category c : reports.getCategories())
        {
            if (c.getName().equals(name))
            {
                return c.getCategoryId();
            }
        }
        throw new IllegalStateException("Category missing: " + name + " (load database/sample_data.sql first)");
    }

    private static ItemReport report(ReportType type, User owner, int categoryId, String title, String description,
                                     String color, String brand, String features, String location, int daysAgo)
    {
        ItemReport r = (type == ReportType.LOST) ? new LostReport() : new FoundReport();
        r.setCategoryId(categoryId);
        r.setTitle(title);
        r.setDescription(description);
        r.setColor(color);
        r.setBrand(brand);
        r.setDistinguishingFeatures(features);
        r.setLocation(location);
        r.setEventDate(LocalDate.now().minusDays(daysAgo));
        reports.createReport(owner, r);
        backdate(r.getReportId(), daysAgo);
        return r;
    }

    /** Makes demo reports look like they were created over the last two weeks. */
    private static void backdate(int reportId, int daysAgo)
    {
        String sql = "UPDATE item_reports SET created_at = ? WHERE report_id = ?";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql))
        {
            ps.setTimestamp(1, Timestamp.valueOf(LocalDate.now().minusDays(daysAgo).atTime(10, 0)));
            ps.setInt(2, reportId);
            ps.executeUpdate();
        }
        catch (SQLException e)
        {
            throw new DataAccessException("Could not backdate the demo report", e);
        }
    }
}