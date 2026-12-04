package br.investimentos.db;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.stream.Collectors;

public class DatabaseManager {

    private static DatabaseManager instance;
    private final String url;

    private final File dataDir;

    private DatabaseManager() {
        String appHome = System.getProperty("app.home", System.getProperty("user.dir"));
        dataDir = new File(appHome, "data");
        dataDir.mkdirs();
        File dbFile = new File(dataDir, "investimentos.db");
        url = "jdbc:sqlite:" + dbFile.getAbsolutePath();
        initSchema();
        runMigrations();
    }

    public static synchronized DatabaseManager getInstance() {
        if (instance == null) instance = new DatabaseManager();
        return instance;
    }

    public Connection getConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(url);
        try (Statement st = conn.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON");
            st.execute("PRAGMA journal_mode = WAL");
        }
        return conn;
    }

    private void runMigrations() {
        String[] cols = {
            "ALTER TABLE gastos ADD COLUMN parcelas_total INTEGER DEFAULT 1",
            "ALTER TABLE gastos ADD COLUMN parcela_numero INTEGER DEFAULT 1",
            "ALTER TABLE gastos ADD COLUMN grupo_parcela TEXT",
            "ALTER TABLE gastos ADD COLUMN fim_mes INTEGER",
            "ALTER TABLE gastos ADD COLUMN fim_ano INTEGER",
            "ALTER TABLE movimentacoes ADD COLUMN periodo_dia INTEGER DEFAULT 1",
            "ALTER TABLE aportes_rv ADD COLUMN periodo_dia INTEGER DEFAULT 1",
            "ALTER TABLE gastos ADD COLUMN periodo_dia INTEGER DEFAULT 1"
        };
        try (Connection conn = DriverManager.getConnection(url);
             Statement st = conn.createStatement()) {
            for (String ddl : cols) {
                try { st.execute(ddl); } catch (SQLException ignored) {}
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to run migrations", e);
        }
        migrateGastosPeriodoNullable();
        migrateVtaMensalPeriodoDia();
        migrateVacMensalPeriodoDia();
        normalizarPeriodoDia();
    }

    /**
     * Imports antigos gravavam periodo_dia = 0. Move esses registros para o dia 1;
     * se já houver um VTA no dia 1 do mesmo mês, ele prevalece sobre o de dia 0.
     */
    private void normalizarPeriodoDia() {
        try (Connection conn = DriverManager.getConnection(url);
             Statement st = conn.createStatement()) {
            conn.setAutoCommit(false);
            try {
                for (String tabela : new String[]{"movimentacoes", "aportes_rv", "gastos"}) {
                    st.execute("UPDATE " + tabela + " SET periodo_dia=1 WHERE periodo_dia IS NULL OR periodo_dia<1");
                }
                st.execute("UPDATE OR IGNORE vta_mensal SET periodo_dia=1 WHERE periodo_dia<1");
                st.execute("DELETE FROM vta_mensal WHERE periodo_dia<1");
                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (Exception e) {
            throw new RuntimeException("Migration failed: normalizar periodo_dia", e);
        }
    }

    private void migrateVtaMensalPeriodoDia() {
        try (Connection conn = DriverManager.getConnection(url);
             Statement st = conn.createStatement()) {
            boolean needsMigration = true;
            try (java.sql.ResultSet rs = st.executeQuery("PRAGMA table_info(vta_mensal)")) {
                while (rs.next()) {
                    if ("periodo_dia".equals(rs.getString("name"))) {
                        needsMigration = false;
                        break;
                    }
                }
            }
            if (!needsMigration) return;

            conn.setAutoCommit(false);
            try {
                st.execute("ALTER TABLE vta_mensal RENAME TO vta_mensal_old");
                st.execute(
                    "CREATE TABLE vta_mensal (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "investimento_id INTEGER NOT NULL REFERENCES investimentos(id) ON DELETE RESTRICT, " +
                    "periodo_dia INTEGER NOT NULL DEFAULT 1, " +
                    "periodo_mes INTEGER NOT NULL, " +
                    "periodo_ano INTEGER NOT NULL, " +
                    "vta REAL NOT NULL, " +
                    "criado_em TEXT DEFAULT (datetime('now','localtime')), " +
                    "atualizado_em TEXT DEFAULT (datetime('now','localtime')), " +
                    "UNIQUE (investimento_id, periodo_dia, periodo_mes, periodo_ano)" +
                    ")"
                );
                st.execute(
                    "INSERT INTO vta_mensal (id,investimento_id,periodo_dia,periodo_mes,periodo_ano,vta,criado_em,atualizado_em) " +
                    "SELECT id,investimento_id,1,periodo_mes,periodo_ano,vta,criado_em,atualizado_em FROM vta_mensal_old"
                );
                st.execute("DROP TABLE vta_mensal_old");
                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (Exception e) {
            throw new RuntimeException("Migration failed: vta_mensal periodo_dia", e);
        }
    }

    /**
     * VAC passa a ter dia. Registros existentes viram dia 1; o mais recente de cada ativo
     * recebe o dia de hoje (limitado ao último dia daquele mês). Roda uma única vez.
     */
    private void migrateVacMensalPeriodoDia() {
        try (Connection conn = DriverManager.getConnection(url);
             Statement st = conn.createStatement()) {
            try (java.sql.ResultSet rs = st.executeQuery("PRAGMA table_info(vac_mensal)")) {
                while (rs.next()) {
                    if ("periodo_dia".equals(rs.getString("name"))) return;
                }
            }

            conn.setAutoCommit(false);
            try {
                st.execute("ALTER TABLE vac_mensal RENAME TO vac_mensal_old");
                st.execute(
                    "CREATE TABLE vac_mensal (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "investimento_id INTEGER NOT NULL REFERENCES investimentos(id) ON DELETE RESTRICT, " +
                    "periodo_dia INTEGER NOT NULL DEFAULT 1, " +
                    "periodo_mes INTEGER NOT NULL, " +
                    "periodo_ano INTEGER NOT NULL, " +
                    "vac REAL NOT NULL, " +
                    "fonte TEXT DEFAULT 'MANUAL', " +
                    "criado_em TEXT DEFAULT (datetime('now','localtime')), " +
                    "atualizado_em TEXT DEFAULT (datetime('now','localtime')), " +
                    "UNIQUE (investimento_id, periodo_dia, periodo_mes, periodo_ano)" +
                    ")"
                );
                st.execute(
                    "INSERT INTO vac_mensal (id,investimento_id,periodo_dia,periodo_mes,periodo_ano,vac,fonte,criado_em,atualizado_em) " +
                    "SELECT id,investimento_id,1,periodo_mes,periodo_ano,vac,fonte,criado_em,atualizado_em FROM vac_mensal_old"
                );
                st.execute("DROP TABLE vac_mensal_old");

                int diaHoje = java.time.LocalDate.now().getDayOfMonth();
                java.util.List<int[]> ultimos = new java.util.ArrayList<>();
                try (java.sql.ResultSet rs = st.executeQuery(
                        "SELECT v.id, v.periodo_mes, v.periodo_ano FROM vac_mensal v " +
                        "WHERE v.id = (SELECT id FROM vac_mensal w WHERE w.investimento_id = v.investimento_id " +
                        "ORDER BY w.periodo_ano DESC, w.periodo_mes DESC LIMIT 1)")) {
                    while (rs.next()) ultimos.add(new int[]{rs.getInt(1), rs.getInt(2), rs.getInt(3)});
                }
                try (java.sql.PreparedStatement ps = conn.prepareStatement(
                        "UPDATE vac_mensal SET periodo_dia=? WHERE id=?")) {
                    for (int[] u : ultimos) {
                        int maxDia = java.time.YearMonth.of(u[2], u[1]).lengthOfMonth();
                        ps.setInt(1, Math.min(diaHoje, maxDia));
                        ps.setInt(2, u[0]);
                        ps.executeUpdate();
                    }
                }
                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (Exception e) {
            throw new RuntimeException("Migration failed: vac_mensal periodo_dia", e);
        }
    }

    private void migrateGastosPeriodoNullable() {
        try (Connection conn = DriverManager.getConnection(url);
             Statement st = conn.createStatement()) {
            boolean needsMigration = false;
            try (java.sql.ResultSet rs = st.executeQuery("PRAGMA table_info(gastos)")) {
                while (rs.next()) {
                    if ("periodo_mes".equals(rs.getString("name")) && rs.getInt("notnull") == 1) {
                        needsMigration = true;
                        break;
                    }
                }
            }
            if (!needsMigration) return;

            conn.setAutoCommit(false);
            try {
                st.execute("ALTER TABLE gastos RENAME TO gastos_old");
                st.execute(
                    "CREATE TABLE gastos (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "tipo TEXT NOT NULL, " +
                    "descricao TEXT NOT NULL, " +
                    "periodo_mes INTEGER, " +
                    "periodo_ano INTEGER, " +
                    "fim_mes INTEGER, " +
                    "fim_ano INTEGER, " +
                    "valor REAL NOT NULL, " +
                    "notas TEXT, " +
                    "parcelas_total INTEGER DEFAULT 1, " +
                    "parcela_numero INTEGER DEFAULT 1, " +
                    "grupo_parcela TEXT, " +
                    "criado_em TEXT DEFAULT (datetime('now','localtime'))" +
                    ")"
                );
                st.execute(
                    "INSERT INTO gastos (id,tipo,descricao,periodo_mes,periodo_ano,valor,notas," +
                    "parcelas_total,parcela_numero,grupo_parcela,criado_em) " +
                    "SELECT id,tipo,descricao,periodo_mes,periodo_ano,valor,notas," +
                    "parcelas_total,parcela_numero,grupo_parcela,criado_em FROM gastos_old"
                );
                st.execute("DROP TABLE gastos_old");
                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (Exception e) {
            throw new RuntimeException("Migration failed: gastos periodo nullable", e);
        }
    }

    /** Cópia consistente do banco (inclui o conteúdo do WAL) em data/investimentos-backup-<timestamp>.db. */
    public File criarBackup() {
        String ts = java.time.LocalDateTime.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        File destino = new File(dataDir, "investimentos-backup-" + ts + ".db");
        try (Connection conn = DriverManager.getConnection(url);
             Statement st = conn.createStatement()) {
            st.execute("VACUUM INTO '" + destino.getAbsolutePath().replace("'", "''") + "'");
        } catch (SQLException e) {
            throw new RuntimeException("Falha ao criar backup do banco", e);
        }
        return destino;
    }

    public void limparBancoDados() {
        String[] tabelas = {
            "vac_mensal", "aportes_rv", "vta_mensal", "vai_anual",
            "movimentacoes", "investimentos",
            "gastos", "cotacoes_dolar", "configuracoes"
        };
        try (Connection conn = DriverManager.getConnection(url);
             Statement st = conn.createStatement()) {
            st.execute("PRAGMA foreign_keys = OFF");
            conn.setAutoCommit(false);
            try {
                for (String tabela : tabelas) {
                    st.execute("DELETE FROM " + tabela);
                }
                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
                st.execute("PRAGMA foreign_keys = ON");
            }
        } catch (Exception e) {
            throw new RuntimeException("Falha ao limpar banco de dados", e);
        }
    }

    private void initSchema() {
        try (InputStream is = getClass().getResourceAsStream("/db/schema.sql")) {
            if (is == null) throw new RuntimeException("schema.sql not found");
            String sql = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))
                    .lines().collect(Collectors.joining("\n"));
            try (Connection conn = DriverManager.getConnection(url);
                 Statement st = conn.createStatement()) {
                for (String stmt : sql.split(";")) {
                    String trimmed = stmt.strip();
                    if (!trimmed.isEmpty()) st.execute(trimmed);
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to init schema", e);
        }
    }
}
