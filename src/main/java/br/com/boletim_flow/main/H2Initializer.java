package br.com.boletim_flow.main;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.h2.tools.Console;
import org.h2.tools.RunScript;

import br.com.boletim_flow.utils.ConexaoBD;

public class H2Initializer {

	public static void main(String[] args) {
	    if (!inicializarBanco()) {
	        return;
	    }
	    iniciarH2Console();
	    System.out.println("[DEBUG]: Aplicação pronta.");
	}

	public static boolean inicializarBanco() {
	    try (Connection conn = ConexaoBD.getConnection()) {
	        executarScript(conn, "/db/schema.sql");
	        inicializarDados(conn);
	        return true;
	    } catch (SQLException | IOException e) {
	        System.err.println("[ERRO]: Falha ao inicializar o banco.");
	        e.printStackTrace();
	        return false;
	    }
	}

	private static void inicializarDados(Connection conn) throws SQLException, IOException {
	    if (!isTabelaVazia(conn, "disciplina")) {
	        System.out.println("[DEBUG]: Dados já existem. data.sql não será executado.");
	        return;
	    }
	    System.out.println("[DEBUG]: Populando banco de dados...");
	    executarScript(conn, "/db/data.sql");
	    System.out.println("[DEBUG]: data.sql executado com sucesso!");
	}

	private static void executarScript(Connection conn, String caminho) throws SQLException, IOException {
	    try (InputStream in = H2Initializer.class.getResourceAsStream(caminho)) {
	        if (in == null) throw new IOException(caminho + " não encontrado no classpath.");
	        RunScript.execute(conn, new InputStreamReader(in, StandardCharsets.UTF_8));
	    }
	}

    private static boolean isTabelaVazia(Connection conn, String tabela) throws SQLException {
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + tabela)) {
            return !rs.next() || rs.getInt(1) == 0;
        }
    }

    private static void iniciarH2Console() {
        Thread t = new Thread(() -> {
            System.out.println("[CONSOLE H2]: http://localhost:8082");
            try {
                Console.main(new String[0]);
            } catch (Exception e) {
                System.err.println("[CONSOLE H2]: Erro ao iniciar.");
                e.printStackTrace();
            }
        }, "H2-Console-Thread");
        t.start();
    }
}