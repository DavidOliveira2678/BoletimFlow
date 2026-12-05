package br.com.boletim_flow.main;

import java.nio.file.Path;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import br.com.boletim_flow.view.GeracaoFrame;

public class App {
    public static void main(String[] args) {
        if (!H2Initializer.inicializarBanco()) {
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(
                    null,
                    "Não foi possível inicializar o banco de dados.",
                    "Erro de inicialização",
                    JOptionPane.ERROR_MESSAGE));
            return;
        }

        SwingUtilities.invokeLater(() -> {
            aplicarLookAndFeelSistema();
            new GeracaoFrame(Path.of("boletins")).setVisible(true);
        });
    }

    private static void aplicarLookAndFeelSistema() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }
    }
}
