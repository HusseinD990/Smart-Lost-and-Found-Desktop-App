# Smart Lost and Found

A JavaFX desktop application for reporting lost belongings, registering found items,
finding possible matches, submitting claims and following their review.

## Requirements
- JDK 17 or newer (developed with 21)
- Maven 3.8 or newer
- MySQL 8

## Setup

1. **Create the database and load the data**
   ```bash
   sudo mysql < database/schema.sql
   sudo mysql < database/sample_data.sql
   ```
   `schema.sql` drops and recreates the `lost_and_found` database, so only run it on a development machine.

2. **Create the application's database user** (replace the password)
   ```bash
   sudo mysql -e "CREATE USER 'lostfound'@'localhost' IDENTIFIED BY 'your_password'; GRANT ALL PRIVILEGES ON lost_and_found.* TO 'lostfound'@'localhost'; FLUSH PRIVILEGES;"
   ```

3. **Create the configuration file**
   ```bash
   cp src/main/resources/config.example.properties src/main/resources/config.properties
   ```
   Edit `config.properties` and set `db.password`. This file is ignored by Git.

4. **Load the demo data** (synthetic users, reports and claims)
   ```bash
   mvn -q compile exec:java -Dexec.mainClass=com.lostandfound.util.DemoDataSeeder
   ```

5. **Run the application**
   ```bash
   mvn javafx:run
   ```

6. **Check the backend without the interface** (optional)
   ```bash
   mvn -q compile exec:java -Dexec.mainClass=com.lostandfound.WorkflowCheck
   ```

## Demo accounts (synthetic data)
| Username | Role | Password |
|---|---|---|
| admin | Administrator | `Admin12345` (only if created by the seeder; otherwise your own) |
| sara, omar, lina | User | `Demo12345` |

The demo data contains a strong match (black Sony headphones), a partial match (brown wallets),
a non-match (watch and backpack), and claims in the states Pending, Under Review, Rejected and Returned.

## Architecture

```
model/      entities and enums (ItemReport is abstract; LostReport and FoundReport extend it)
dao/        JDBC data access, prepared statements only
service/    business rules: authentication, authorization, claim workflow, notifications, statistics, JSON
json/       JSON structures (DTOs) and file reading and writing (Gson)
util/       image handling and the demo data seeder
matching/, tasks/, controller/, dashboard/, animation/   JavaFX interface, matching and background work
```

Controllers call services only. Services call DAOs. DAOs are the only classes that touch SQL.

## Database
Tables: `users`, `categories`, `item_reports`, `claims`, `notifications`, `activity_history`, `match_dismissals`.
One category has many reports. One user has many reports, claims and notifications.
A claim belongs to one found report and one claimant, and may name a reviewer.
Deleting a user cascades to their data. A category that is still in use cannot be deleted.

## Claim workflow
```
PENDING -> UNDER_REVIEW -> APPROVED -> RETURNED
                       \-> REJECTED
```
Only administrators review. A decision needs a reason, and the reviewer and date are recorded.
A match score never approves a claim: matches are suggestions and ownership is decided by an administrator.

## JSON format
```json
{
  "version": 1,
  "exportedAt": "2026-11-29T16:20:05",
  "reports": [
    {
      "reportId": 204,
      "reportType": "FOUND",
      "title": "Black wireless headphones",
      "category": "Electronic Devices",
      "color": "Black",
      "brand": "Sony",
      "eventDate": "2026-11-28",
      "locationDescription": "University library",
      "reportStatus": "OPEN",
      "createdAt": "2026-11-28T14:05:11",
      "possibleMatchIds": [198, 201]
    }
  ],
  "claimSummaries": [
    { "claimId": 31, "foundReportId": 204, "status": "APPROVED",
      "createdAt": "2026-11-28T18:00:00", "decisionDate": "2026-11-29T09:30:00" }
  ]
}
```

| Field | Notes |
|---|---|
| `version` | Required. Only version 1 is accepted. |
| `reportType` | `LOST` or `FOUND`. Required. |
| `title`, `category`, `eventDate` | Required. The category is matched by name, ignoring case. `eventDate` is `yyyy-MM-dd` and not in the future. |
| `reportStatus` | Optional, default `OPEN`. Only administrators may import `RETURNED` or `EXPIRED`. |
| `possibleMatchIds` | Export only, supplied by the matching engine. |
| `claimSummaries` | Administrator exports only. |

Import rules: every imported report belongs to the importing user, and `reportId`, owner and image path in the file are ignored.
A report with the same type, title and date as an existing one is skipped as a duplicate.
A bad record is reported and skipped, while a malformed file, a missing or unsupported version, or a file over 10 MB is rejected.
Exports never contain passwords, hashes, tokens, claimant or reviewer ids, ownership details or decision reasons.

## Security
- Passwords are stored as salted BCrypt hashes. Login failures use one generic message.
- Registration always creates regular users. Only an administrator can promote someone.
- Users can change or delete only their own reports and claims. Administrators can manage all.
- Private ownership evidence is visible only to the claimant and administrators. The finder receives claims without evidence.
- All SQL uses prepared statements. Database credentials live in `config.properties`, which is not committed.
- Uploaded images are checked for type, size and file header, and stored under random names in `uploads/`.
- Destructive actions (deleting a report, withdrawing a claim) should be confirmed in the interface.