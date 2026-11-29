package com.lostandfound.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Set;

public class MatchDismissalDAO {

    /** Dismissing the same pair twice is harmless: INSERT IGNORE skips the duplicate. */
    public void insert(int userId, int lostReportId, int foundReportId)
    {
        String sql = "INSERT IGNORE INTO match_dismissals (user_id, lost_report_id, found_report_id) VALUES (?, ?, ?)";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql))
        {
            ps.setInt(1, userId);
            ps.setInt(2, lostReportId);
            ps.setInt(3, foundReportId);
            ps.executeUpdate();
        }
        catch (SQLException e)
        {
            throw new DataAccessException("Could not save the dismissed match", e);
        }
    }

    /** The found-report ids this user has marked as "not a match" for one lost report. */
    public Set<Integer> findDismissedFoundIds(int userId, int lostReportId)
    {
        String sql = "SELECT found_report_id FROM match_dismissals WHERE user_id = ? AND lost_report_id = ?";
        Set<Integer> ids = new HashSet<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql))
        {
            ps.setInt(1, userId);
            ps.setInt(2, lostReportId);
            try (ResultSet rs = ps.executeQuery())
            {
                while (rs.next())
                {
                    ids.add(rs.getInt("found_report_id"));
                }
            }
        }
        catch (SQLException e)
        {
            throw new DataAccessException("Could not load dismissed matches", e);
        }
        return ids;
    }

    public void delete(int userId, int lostReportId, int foundReportId)
    {
        String sql = "DELETE FROM match_dismissals WHERE user_id = ? AND lost_report_id = ? AND found_report_id = ?";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql))
        {
            ps.setInt(1, userId);
            ps.setInt(2, lostReportId);
            ps.setInt(3, foundReportId);
            ps.executeUpdate();
        }
        catch (SQLException e)
        {
            throw new DataAccessException("Could not undo the dismissed match", e);
        }
    }
}