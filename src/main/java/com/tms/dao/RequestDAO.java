package com.tms.dao;

import com.tms.config.Database;
import com.tms.model.Client;
import com.tms.model.Request;
import com.tms.model.RequestState;
import com.tms.model.RequestType;
import com.tms.service.RequestSearchCriteria;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class RequestDAO {

    public void insert(Request r) throws SQLException {
        String sql = "INSERT INTO requests (type, client_id, state, load_description, quantity, weight_per_item) SELECT ?, id, ?, ?, ?, ? FROM clients WHERE id=? AND archived=FALSE";
        try (PreparedStatement ps = Database.getConnection().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, r.getType().name());
            ps.setString(2, r.getState().name());
            ps.setString(3, r.getLoadDescription());
            ps.setObject(4, r.getQuantity(), java.sql.Types.INTEGER);
            ps.setBigDecimal(5, r.getWeightPerItem());
            ps.setInt(6, r.getClient().getId());
            if (ps.executeUpdate() != 1) throw new SQLException("Le client sélectionné n’est plus actif.");
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) r.setId(keys.getInt(1));
            }
        }
    }

    public void updateDraft(Request r) throws SQLException {
        RecordMutation.change("""
                UPDATE requests r JOIN clients c ON c.id=? AND c.archived=FALSE
                SET r.client_id=c.id, r.type=?, r.load_description=?, r.quantity=?, r.weight_per_item=?
                WHERE r.id=? AND r.state='DRAFT'
                AND NOT EXISTS (SELECT 1 FROM missions m WHERE m.request_id=r.id)
                AND NOT EXISTS (SELECT 1 FROM payments p WHERE p.request_id=r.id)
                """, "Seul un brouillon sans mission ni paiement peut être modifié avec un client actif.",
                r.getClient().getId(), r.getType().name(), r.getLoadDescription(), r.getQuantity(),
                r.getWeightPerItem(), r.getId());
    }

    public void delete(int id) throws SQLException {
        RecordMutation.delete("DELETE FROM requests WHERE id=? AND state IN ('DRAFT','VALIDATED','CANCELLED')", id,
                "Une demande clôturée ne peut pas être supprimée, ou la demande n’existe plus.",
                "Cette demande est liée à une mission ou à un paiement. La suppression est bloquée.");
    }

    public void updateState(int requestId, RequestState previous, RequestState next) throws SQLException {
        RecordMutation.change("""
                UPDATE requests r SET state=? WHERE id=? AND state=?
                AND (? <> 'CANCELLED' OR (
                    NOT EXISTS (SELECT 1 FROM missions m WHERE m.request_id=r.id AND m.state <> 'CANCELLED')
                    AND NOT EXISTS (SELECT 1 FROM payments p WHERE p.request_id=r.id AND p.state='CONFIRMED')))
                """, "La demande a changé ou elle est liée à une mission ou à un paiement confirmé.",
                next.name(), requestId, previous.name(), next.name());
    }

    public List<Request> search(RequestSearchCriteria criteria) throws SQLException {
        RequestSearchQuery query = RequestSearchQuery.from(criteria);
        List<Request> list = new ArrayList<>();
        try (PreparedStatement ps = Database.getConnection().prepareStatement(query.sql())) {
            for (int i = 0; i < query.parameters().size(); i++) {
                ps.setObject(i + 1, query.parameters().get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapRow(rs));
            }
        }
        return list;
    }

    public List<Request> findAll() throws SQLException {
        List<Request> list = new ArrayList<>();
        String sql = "SELECT r.id, r.type, r.state, r.created_at, r.load_description, r.quantity, r.weight_per_item, " +
                "c.id AS c_id, c.name AS c_name, c.phone AS c_phone " +
                "FROM requests r " +
                "JOIN clients c ON r.client_id = c.id " +
                "ORDER BY r.created_at DESC";

        try (Statement st = Database.getConnection().createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) list.add(mapRow(rs));
        }
        return list;
    }

    private Request mapRow(ResultSet rs) throws SQLException {
        Request r = new Request();
        r.setId(rs.getInt("id"));
        r.setType(RequestType.valueOf(rs.getString("type")));
        r.setState(RequestState.valueOf(rs.getString("state")));
        Timestamp createdAt = rs.getTimestamp("created_at");
        if (createdAt != null) r.setCreatedAt(createdAt.toLocalDateTime());
        r.setLoadDescription(rs.getString("load_description"));
        r.setQuantity(rs.getObject("quantity") != null ? rs.getInt("quantity") : null);
        r.setWeightPerItem(rs.getBigDecimal("weight_per_item"));

        Client c = new Client();
        c.setId(rs.getInt("c_id"));
        c.setName(rs.getString("c_name"));
        c.setPhone(rs.getString("c_phone"));
        r.setClient(c);
        return r;
    }
}