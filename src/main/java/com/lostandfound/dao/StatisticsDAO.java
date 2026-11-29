package com.lostandfound.dao;

import com.lostandfound.model.ClaimStatus;
import com.lostandfound.model.DailyCount;
import com.lostandfound.model.ReportStatus;
import com.lostandfound.model.ReportType;
import com.lostandfound.model.StatisticsFilter;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class StatisticsDAO {

    /** Number of reports, optionally limited to one type and/or one status. */
    public int countReports(StatisticsFilter filter, Integer ownerId, ReportType type, ReportStatus status)
    {
        Clause w = reportClause(filter, ownerId);
        if (type != null)
        {
            w.and("r.report_type = ?", type.name());
        }
        if (status != null)
        {
            w.and("r.status = ?", status.name());
        }
        String sql = "SELECT COUNT(*) FROM item_reports r" + w.sql;
        return run(sql, w.params, rs -> {
            rs.next();
            return rs.getInt(1);
        });
    }

    /** Category name to number of reports, largest first. */
    public Map<String, Integer> reportsByCategory(StatisticsFilter filter, Integer ownerId)
    {
        Clause w = reportClause(filter, ownerId);
        String sql = "SELECT c.name, COUNT(*) AS total "
                   + "FROM item_reports r JOIN categories c ON r.category_id = c.category_id"
                   + w.sql + " GROUP BY c.name ORDER BY total DESC, c.name";
        return run(sql, w.params, rs -> {
            Map<String, Integer> map = new LinkedHashMap<>();
            while (rs.next())
            {
                map.put(rs.getString("name"), rs.getInt("total"));
            }
            return map;
        });
    }

    /** One entry per day that has at least one report, oldest first. */
    public List<DailyCount> reportsPerDay(StatisticsFilter filter, Integer ownerId)
    {
        Clause w = reportClause(filter, ownerId);
        String sql = "SELECT DATE(r.created_at) AS day, r.report_type, COUNT(*) AS total FROM item_reports r"
                   + w.sql + " GROUP BY DATE(r.created_at), r.report_type ORDER BY day";
        return run(sql, w.params, rs -> {
            Map<LocalDate, int[]> days = new TreeMap<>();   // [0] = lost, [1] = found
            while (rs.next())
            {
                LocalDate day = rs.getDate("day").toLocalDate();
                int[] counts = days.computeIfAbsent(day, d -> new int[2]);
                int index = "LOST".equals(rs.getString("report_type")) ? 0 : 1;
                counts[index] = rs.getInt("total");
            }
            List<DailyCount> list = new ArrayList<>();
            for (Map.Entry<LocalDate, int[]> e : days.entrySet())
            {
                list.add(new DailyCount(e.getKey(), e.getValue()[0], e.getValue()[1]));
            }
            return list;
        });
    }

    /**
     * Claims grouped by status. The report filter applies to the found report each claim is on.
     * Pass claimantId to count only that user's own claims, or null for all claims.
     */
    public Map<ClaimStatus, Integer> claimCountsByStatus(StatisticsFilter filter, Integer claimantId)
    {
        Clause w = reportClause(filter, null);
        if (claimantId != null)
        {
            w.and("c.claimant_id = ?", claimantId);
        }
        String sql = "SELECT c.status, COUNT(*) AS total "
                   + "FROM claims c JOIN item_reports r ON c.found_report_id = r.report_id"
                   + w.sql + " GROUP BY c.status";
        return run(sql, w.params, rs -> {
            Map<ClaimStatus, Integer> map = new EnumMap<>(ClaimStatus.class);
            while (rs.next())
            {
                map.put(ClaimStatus.valueOf(rs.getString("status")), rs.getInt("total"));
            }
            return map;
        });
    }

    // ---------- helpers ----------

    /** Builds a WHERE clause piece by piece; the values always travel separately as ? parameters. */
    private static final class Clause {
        private final StringBuilder sql = new StringBuilder(" WHERE 1=1");
        private final List<Object> params = new ArrayList<>();

        void and(String condition, Object value)
        {
            sql.append(" AND ").append(condition);
            params.add(value);
        }
    }

    @FunctionalInterface
    private interface RowReader<T> {
        T read(ResultSet rs) throws SQLException;
    }

    /** Conditions on the report table, aliased as r. A null ownerId means every user's reports. */
    private Clause reportClause(StatisticsFilter f, Integer ownerId)
    {
        Clause w = new Clause();
        if (ownerId != null)
        {
            w.and("r.user_id = ?", ownerId);
        }
        if (f != null)
        {
            if (f.getFrom() != null)
            {
                w.and("r.created_at >= ?", Timestamp.valueOf(f.getFrom().atStartOfDay()));
            }
            if (f.getTo() != null)
            {
                // "to" is inclusive, so stop just before the start of the following day
                w.and("r.created_at < ?", Timestamp.valueOf(f.getTo().plusDays(1).atStartOfDay()));
            }
            if (f.getCategoryId() != null)
            {
                w.and("r.category_id = ?", f.getCategoryId());
            }
            if (f.getStatus() != null)
            {
                w.and("r.status = ?", f.getStatus().name());
            }
        }
        return w;
    }

    private <T> T run(String sql, List<Object> params, RowReader<T> reader)
    {
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql))
        {
            for (int i = 0; i < params.size(); i++)
            {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery())
            {
                return reader.read(rs);
            }
        }
        catch (SQLException e)
        {
            throw new DataAccessException("Could not load statistics", e);
        }
    }
}