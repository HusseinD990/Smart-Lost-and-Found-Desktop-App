package com.lostandfound;

import com.lostandfound.dao.NotificationDAO;
import com.lostandfound.dao.UserDAO;
import com.lostandfound.json.*;
import com.lostandfound.model.*;
import com.lostandfound.service.*;
import com.lostandfound.util.ImageUtil;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** End-to-end check of the backend: registration to successful return. Cleans up after itself. */
public class WorkflowCheck {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        UserDAO users = new UserDAO();
        NotificationDAO notificationDAO = new NotificationDAO();
        AuthenticationService auth = new AuthenticationService();
        ItemReportService reports = new ItemReportService();
        ClaimService claims = new ClaimService();
        NotificationService notifications = new NotificationService();
        MatchDismissalService dismissals = new MatchDismissalService();
        ActivityService activity = new ActivityService();
        StatisticsService stats = new StatisticsService();
        JsonService json = new JsonService();

        User admin = users.findByUsername("admin")
                          .orElseThrow(() -> new IllegalStateException("No admin found. Create one or run DemoDataSeeder first"));

        long t = System.currentTimeMillis();
        List<User> created = new ArrayList<>();
        List<Integer> claimIds = new ArrayList<>();
        List<String> images = new ArrayList<>();
        Path dir = Files.createTempDirectory("lostfound-check");

        try {
            // ---------- 1. Authentication ----------
            System.out.println("--- 1. Authentication ---");
            User alice = auth.register("alice" + t, "alice" + t + "@test.com", "Alice", "password123");
            created.add(alice);
            User bob = auth.register("bob" + t, "bob" + t + "@test.com", "Bob", "password123");
            created.add(bob);
            User carol = auth.register("carol" + t, "carol" + t + "@test.com", "Carol", "password123");
            created.add(carol);

            check("login with the right password", auth.login("alice" + t, "password123").getUserId() == alice.getUserId());
            check("wrong password is rejected", blocked(() -> auth.login("alice" + t, "wrong-password")));
            check("duplicate username is rejected",
                  blocked(() -> auth.register("alice" + t, "other" + t + "@test.com", "Other", "password123")));
            check("short password is rejected",
                  blocked(() -> auth.register("short" + t, "short" + t + "@test.com", "Short", "abc")));
            check("new users are never administrators", !alice.isAdmin());

            // ---------- 2. Reports ----------
            System.out.println("--- 2. Reports ---");
            int electronics = categoryId(reports, "Electronic Devices");

            LostReport lost = new LostReport();
            lost.setCategoryId(electronics);
            lost.setTitle("Black wireless headphones");
            lost.setColor("Black");
            lost.setBrand("Sony");
            lost.setEventDate(LocalDate.now().minusDays(2));
            lost.setLocation("University library");
            reports.createReport(alice, lost);

            FoundReport found = new FoundReport();
            found.setCategoryId(electronics);
            found.setTitle("Black headphones");
            found.setColor("Black");
            found.setBrand("Sony");
            found.setEventDate(LocalDate.now().minusDays(1));
            found.setLocation("University library");
            reports.createReport(bob, found);

            check("reports were saved with ids", lost.getReportId() > 0 && found.getReportId() > 0);
            check("a report in the future is rejected", blocked(() -> {
                LostReport bad = new LostReport();
                bad.setCategoryId(electronics);
                bad.setTitle("From the future");
                bad.setEventDate(LocalDate.now().plusDays(3));
                reports.createReport(alice, bad);
            }));
            ItemReport toEdit = reports.getReport(found.getReportId());
            toEdit.setTitle("Hijacked");
            check("another user cannot edit a report", blocked(() -> reports.updateReport(alice, toEdit)));
            check("search finds the found report",
                  reports.search("headphones", null, null, null, null, null, null, ReportType.FOUND).stream()
                         .anyMatch(r -> r.getReportId() == found.getReportId()));
            check("open found reports include the candidate",
                  reports.getOpenReports(ReportType.FOUND).stream()
                         .anyMatch(r -> r.getReportId() == found.getReportId()));

            // ---------- 3. Match suggestion and dismissal ----------
            System.out.println("--- 3. Match suggestion ---");
            notifications.notifyPossibleMatch(alice.getUserId(), "A found item may match your lost report", found.getReportId());
            check("possible-match notification is unread", notifications.getUnreadCount(alice) == 1);
            dismissals.dismiss(alice, lost.getReportId(), found.getReportId());
            check("dismissed match is remembered",
                  dismissals.getDismissedFoundIds(alice, lost.getReportId()).contains(found.getReportId()));
            check("another user cannot dismiss on Alice's report",
                  blocked(() -> dismissals.dismiss(bob, lost.getReportId(), found.getReportId())));
            dismissals.undoDismiss(alice, lost.getReportId(), found.getReportId());

            // ---------- 4. Claim ----------
            System.out.println("--- 4. Claim ---");
            check("the finder cannot claim their own item", blocked(() ->
                  claims.submitClaim(bob, found.getReportId(), "I definitely own this item")));
            Claim claim = claims.submitClaim(alice, found.getReportId(),
                                             "Left earcup is scratched and my initials are inside the case");
            claimIds.add(claim.getClaimId());
            check("claim starts as PENDING", claim.getStatus() == ClaimStatus.PENDING);
            check("duplicate active claim is rejected", blocked(() ->
                  claims.submitClaim(alice, found.getReportId(), "Left earcup is scratched and my initials are inside")));
            check("a stranger cannot read the claim", blocked(() -> claims.getClaim(carol, claim.getClaimId())));
            check("the finder cannot read the claim", blocked(() -> claims.getClaim(bob, claim.getClaimId())));
            check("the claimant sees the evidence", claims.getClaim(alice, claim.getClaimId()).getOwnershipDetails() != null);
            check("the finder's claim list has no evidence",
                  claims.getClaimsOnReport(bob, found.getReportId()).get(0).getOwnershipDetails() == null);

            // ---------- 5. Review ----------
            System.out.println("--- 5. Review ---");
            check("a normal user cannot start a review", blocked(() -> claims.startReview(alice, claim.getClaimId())));
            check("approval needs a review first", blocked(() -> claims.approve(admin, claim.getClaimId(), "Looks right")));
            claims.startReview(admin, claim.getClaimId());
            check("claim is UNDER_REVIEW", claims.getClaim(admin, claim.getClaimId()).getStatus() == ClaimStatus.UNDER_REVIEW);
            check("a decision needs a reason", blocked(() -> claims.approve(admin, claim.getClaimId(), "  ")));
            claims.approve(admin, claim.getClaimId(), "Described the damage and the initials correctly");
            Claim approved = claims.getClaim(admin, claim.getClaimId());
            check("claim is APPROVED with reviewer and date",
                  approved.getStatus() == ClaimStatus.APPROVED && approved.getReviewerId() == admin.getUserId()
                  && approved.getDecisionDate() != null);
            check("an approved claim cannot be withdrawn", blocked(() -> claims.withdrawClaim(alice, claim.getClaimId())));
            claims.markReturned(admin, claim.getClaimId());
            check("claim is RETURNED", claims.getClaim(admin, claim.getClaimId()).getStatus() == ClaimStatus.RETURNED);
            check("found report is RETURNED", reports.getReport(found.getReportId()).getStatus() == ReportStatus.RETURNED);
            check("a returned report cannot be deleted by a stranger", blocked(() -> reports.deleteReport(carol, found.getReportId())));

            // ---------- 6. Notifications and activity ----------
            System.out.println("--- 6. Notifications and activity ---");
            check("Alice was notified at every step", notifications.getUnreadCount(alice) == 4);
            notifications.markAllAsRead(alice);
            check("mark all as read works", notifications.getUnreadCount(alice) == 0);
            check("the timeline records the claim",
                  activity.getRecentActivity(alice, 50).stream().anyMatch(a -> "CLAIM_SUBMITTED".equals(a.getAction())));
            check("claim history is available to the claimant", !claims.getClaimHistory(alice, claim.getClaimId()).isEmpty());

            // ---------- 7. Statistics ----------
            System.out.println("--- 7. Statistics ---");
            DashboardStats aliceStats = stats.getDashboardStats(alice, StatisticsFilter.none());
            check("Alice sees her own lost report only", aliceStats.getTotalLost() == 1 && aliceStats.getTotalFound() == 0);
            DashboardStats bobStats = stats.getDashboardStats(bob, StatisticsFilter.none());
            check("Bob's return rate is 100%", bobStats.getTotalFound() == 1 && bobStats.getReturnRate() == 1.0);
            check("the administrator sees the whole system",
                  stats.getDashboardStats(admin, StatisticsFilter.none()).getTotalFound() >= 1);

            // ---------- 8. JSON ----------
            System.out.println("--- 8. JSON ---");
            Path file = dir.resolve("alice.json");
            json.exportMyReports(alice, file);
            String content = Files.readString(file);
            check("export contains the report", content.contains("Black wireless headphones"));
            check("export has no private data",
                  !content.contains("password") && !content.contains("$2a$") && !content.contains("ownership"));
            ImportResult imported = json.importReports(carol, file, null);
            check("import creates the report for the importing user",
                  imported.getImported() == 1 && reports.getMyReports(carol).size() == 1);
            check("importing the same file again finds the duplicate",
                  json.importReports(carol, file, null).getDuplicates() == 1);
            Files.writeString(dir.resolve("broken.json"), "{ not json");
            check("malformed JSON is rejected", blocked(() -> json.importReports(carol, dir.resolve("broken.json"), null)));

            // ---------- 9. Images ----------
            System.out.println("--- 9. Images ---");
            byte[] pngHeader = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};
            Path goodImage = dir.resolve("photo.png");
            Files.write(goodImage, pngHeader);
            String stored = ImageUtil.saveImage(goodImage);
            images.add(stored);
            check("a valid image is stored under uploads/", stored.startsWith("uploads/") && ImageUtil.resolve(stored) != null);
            Files.writeString(dir.resolve("fake.png"), "this is not an image");
            check("a text file renamed to .png is rejected", blocked(() -> ImageUtil.saveImage(dir.resolve("fake.png"))));
            Files.write(dir.resolve("notes.txt"), pngHeader);
            check("an unsupported extension is rejected", blocked(() -> ImageUtil.saveImage(dir.resolve("notes.txt"))));
            check("a missing file is rejected", blocked(() -> ImageUtil.saveImage(dir.resolve("missing.png"))));
            check("a missing stored image resolves to null", ImageUtil.resolve("uploads/does-not-exist.png") == null);
            check("paths outside uploads/ are refused", ImageUtil.resolve("../secret.png") == null);
        }
        finally {
            for (Notification n : notificationDAO.findByUser(admin.getUserId())) {
                if (n.getRelatedId() != null && claimIds.contains(n.getRelatedId())) {
                    notificationDAO.delete(n.getNotificationId());
                }
            }
            for (User u : created) {
                users.delete(u.getUserId());
            }
            for (String image : images) {
                ImageUtil.delete(image);
            }
            try (var files = Files.list(dir)) {
                files.forEach(p -> p.toFile().delete());
            }
            dir.toFile().delete();
        }

        System.out.println();
        System.out.println(passed + " checks passed, " + failed + " failed");
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void check(String name, boolean ok) {
        if (ok) {
            passed++;
            System.out.println("PASS  " + name);
        } else {
            failed++;
            System.out.println("FAIL  " + name);
        }
    }

    /** True when the action throws a ServiceException (or AuthorizationException). */
    private static boolean blocked(Runnable action) {
        try {
            action.run();
            return false;
        } catch (ServiceException e) {
            return true;
        }
    }

    private static int categoryId(ItemReportService service, String name) {
        for (Category c : service.getCategories()) {
            if (c.getName().equals(name)) {
                return c.getCategoryId();
            }
        }
        throw new IllegalStateException("Category missing: " + name);
    }
}