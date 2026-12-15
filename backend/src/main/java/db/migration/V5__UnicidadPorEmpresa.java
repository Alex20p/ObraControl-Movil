package db.migration;

import java.sql.*;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

public class V5__UnicidadPorEmpresa extends BaseJavaMigration {
    @Override
    public void migrate(Context context) throws SQLException {
        ajustar(context.getConnection(), "obras", "codigo");
        ajustar(context.getConnection(), "invitaciones_google", "correo");
    }

    // H2 y PostgreSQL generan nombres diferentes para las restricciones originales.
    private void ajustar(Connection c, String tabla, String campo) throws SQLException {
        String nombre;
        try (var q = c.prepareStatement("""
                SELECT t.constraint_name FROM information_schema.table_constraints t
                JOIN information_schema.key_column_usage k
                  USING (constraint_schema, constraint_name, table_name)
                WHERE t.table_schema=current_schema AND t.constraint_type='UNIQUE'
                  AND t.table_name=? AND k.column_name=?
                """)) {
            q.setString(1, tabla);
            q.setString(2, campo);
            try (var rs = q.executeQuery()) {
                if (!rs.next()) throw new SQLException("Falta la restricción de " + tabla);
                nombre = rs.getString(1);
            }
        }
        try (var st = c.createStatement()) {
            st.execute("ALTER TABLE " + tabla + " DROP CONSTRAINT " + st.enquoteIdentifier(nombre, true));
            st.execute("ALTER TABLE " + tabla + " ADD UNIQUE(empresa_id," + campo + ")");
        }
    }
}
