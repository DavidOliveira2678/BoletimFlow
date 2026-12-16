package br.com.boletim_flow.view;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.text.BadLocationException;
import javax.swing.text.Element;

import br.com.boletim_flow.controller.GeracaoController;
import br.com.boletim_flow.controller.GeracaoView;
import br.com.boletim_flow.data.AlunoDAO;
import br.com.boletim_flow.worker.GeradorBoletimWorker;

/**
 * Janela principal do BoletimFlow inspirada no protótipo da equipe.
 */
public class GeracaoFrame extends JFrame implements GeracaoView {

    private static final int MAX_LINHAS_LOG = 500;
    private static final DateTimeFormatter FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final NumberFormat FORMATO_INTEIRO = NumberFormat.getIntegerInstance(Locale.of("pt", "BR"));

    private static final Color COR_TOPO_AZUL_ESCURO = new Color(7, 23, 94);
    private static final Color COR_BARRA_ABAS = new Color(224, 224, 224);
    private static final Color COR_ABA_ATIVA = new Color(255, 248, 214);
    private static final Color COR_ABA_INATIVA = new Color(245, 240, 220);
    private static final Color COR_FUNDO_BRANCO = Color.WHITE;
    private static final Color COR_CARD_CINZA = new Color(220, 220, 220);
    private static final Color COR_BOTAO_VERDE_AGUA = new Color(30, 142, 133);
    private static final Color COR_BOTAO_DESABILITADO = new Color(150, 185, 182);
    private static final Color COR_CABECALHO_LOG = new Color(75, 110, 155);
    private static final Color COR_STATUS_VERDE = new Color(38, 150, 68);
    private static final Color COR_STATUS_LARANJA = new Color(200, 115, 20);
    private static final Color COR_STATUS_VERMELHO = new Color(185, 45, 45);
    private static final Color COR_TEXTO_ESCURO = new Color(35, 35, 35);

    private Path pastaDestino;
    private GeracaoController controller;

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel painelConteudoAbas = new JPanel(cardLayout);
    private final JButton[] botoesAbas = new JButton[3];

    private final JLabel lblRelogio = new JLabel();
    private final JLabel lblContexto = new JLabel("Carregando total de alunos...");
    private final JSpinner spnThreads;
    private final JProgressBar barraProgresso = new JProgressBar(0, 100);

    private final JButton btnSelecionarPasta = criarBotaoAcao("Selecionar pasta");
    private final JButton btnGerar = criarBotaoAcao("Gerar boletins");
    private final JButton btnCancelar = criarBotaoAcao("Cancelar");
    private final JButton btnAbrirPasta = criarBotaoAcao("Abrir pasta");

    private final JLabel lblStatus = new JLabel("Pronto");
    private final JLabel lblConcluidos = new JLabel("0");
    private final JLabel lblFalhas = new JLabel("0");
    private final JLabel lblTempo = new JLabel("00:00:00");
    private final JLabel lblPastaSaida = new JLabel();
    private final JTextArea txtLog = new JTextArea(10, 60);

    private final Timer timerRelogio;
    private final Timer timerDecorrido;
    private long inicioGeracaoMs;
    private boolean fecharAoFinalizar;

    public GeracaoFrame(Path pastaDestino) {
        super("BoletimFlow — Gerador de Boletins");
        this.pastaDestino = pastaDestino;
        this.controller = new GeracaoController(this, pastaDestino);

        int padraoThreads = Math.max(1, controller.nThreadsPadrao());
        this.spnThreads = new JSpinner(new SpinnerNumberModel(padraoThreads, 1, 64, 1));

        this.timerRelogio = new Timer(1000, e -> atualizarRelogio());
        this.timerDecorrido = new Timer(200, e -> atualizarTempoDecorrido());

        configurarJanela();
        montarLayout();
        registrarEventos();
        atualizarTextoPastaSaida();
        definirEstado(Estado.OCIOSO);

        atualizarRelogio();
        timerRelogio.start();
        carregarContagemAlunos();
    }

    private void configurarJanela() {
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setSize(840, 600);
        setMinimumSize(new Dimension(720, 520));
        setLocationRelativeTo(null);
    }

    private void montarLayout() {
        JPanel raiz = new JPanel(new BorderLayout());
        raiz.setBackground(COR_FUNDO_BRANCO);

        JPanel topoCompleto = new JPanel();
        topoCompleto.setLayout(new BoxLayout(topoCompleto, BoxLayout.Y_AXIS));
        topoCompleto.add(criarBarraSuperior());
        topoCompleto.add(criarBarraAbas());

        painelConteudoAbas.setBackground(COR_FUNDO_BRANCO);
        painelConteudoAbas.add(criarAbaGeracao(), "ABA_1");
        painelConteudoAbas.add(criarAbaPlaceholder("Comparativo de Desempenho", "Espaço reservado para o comparativo de 1, 2, 4, 8 e 16 threads."), "ABA_2");
        painelConteudoAbas.add(criarAbaPlaceholder("Consulta de Alunos", "Espaço reservado para consulta de alunos e boletim individual."), "ABA_3");

        raiz.add(topoCompleto, BorderLayout.NORTH);
        raiz.add(painelConteudoAbas, BorderLayout.CENTER);
        setContentPane(raiz);
    }

    private JPanel criarBarraSuperior() {
        JPanel barra = new JPanel(new BorderLayout());
        barra.setBackground(COR_TOPO_AZUL_ESCURO);
        barra.setBorder(BorderFactory.createEmptyBorder(14, 20, 14, 20));

        JLabel lblTitulo = new JLabel("BoletimFlow");
        lblTitulo.setForeground(Color.WHITE);
        lblTitulo.setFont(new Font("SansSerif", Font.BOLD, 24));

        lblRelogio.setForeground(new Color(220, 230, 255));
        lblRelogio.setFont(new Font("SansSerif", Font.PLAIN, 13));

        barra.add(lblTitulo, BorderLayout.WEST);
        barra.add(lblRelogio, BorderLayout.EAST);
        return barra;
    }

    private JPanel criarBarraAbas() {
        JPanel barra = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 8));
        barra.setBackground(COR_BARRA_ABAS);
        barra.setBorder(BorderFactory.createEmptyBorder(2, 12, 2, 12));

        String[] nomes = { "Geração de Boletins", "Desempenho", "Consulta de Alunos" };
        String[] cards = { "ABA_1", "ABA_2", "ABA_3" };

        for (int i = 0; i < nomes.length; i++) {
            final int indice = i;
            JButton btnAba = new JButton(nomes[i]);
            btnAba.setFocusPainted(false);
            btnAba.setBorderPainted(false);
            btnAba.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            btnAba.setFont(new Font("SansSerif", Font.PLAIN, 13));
            btnAba.setForeground(COR_TEXTO_ESCURO);
            btnAba.setBorder(BorderFactory.createEmptyBorder(6, 22, 6, 22));
            btnAba.addActionListener(e -> selecionarAba(indice, cards[indice]));
            botoesAbas[i] = btnAba;
            barra.add(btnAba);
        }

        selecionarAba(0, cards[0]);
        return barra;
    }

    private void selecionarAba(int indiceAtivo, String nomeCard) {
        for (int i = 0; i < botoesAbas.length; i++) {
            boolean ativa = (i == indiceAtivo);
            botoesAbas[i].setBackground(ativa ? COR_ABA_ATIVA : COR_ABA_INATIVA);
            botoesAbas[i].setFont(botoesAbas[i].getFont().deriveFont(ativa ? Font.BOLD : Font.PLAIN));
        }
        cardLayout.show(painelConteudoAbas, nomeCard);
    }

    private JPanel criarAbaGeracao() {
        JPanel painel = new JPanel(new BorderLayout(0, 14));
        painel.setBackground(COR_FUNDO_BRANCO);
        painel.setBorder(BorderFactory.createEmptyBorder(16, 20, 18, 20));

        JPanel blocoSuperior = new JPanel();
        blocoSuperior.setLayout(new BoxLayout(blocoSuperior, BoxLayout.Y_AXIS));
        blocoSuperior.setBackground(COR_FUNDO_BRANCO);

        blocoSuperior.add(criarCardConfiguracaoEProgresso());
        blocoSuperior.add(Box.createVerticalStrut(14));
        blocoSuperior.add(criarBarraBotoes());
        blocoSuperior.add(Box.createVerticalStrut(14));
        blocoSuperior.add(criarCardStatus());

        painel.add(blocoSuperior, BorderLayout.NORTH);
        painel.add(criarCardLog(), BorderLayout.CENTER);
        return painel;
    }

    private JPanel criarCardConfiguracaoEProgresso() {
        JPanel card = new JPanel(new GridBagLayout());
        card.setBackground(COR_CARD_CINZA);
        card.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 8, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        lblContexto.setFont(new Font("SansSerif", Font.BOLD, 14));
        lblContexto.setForeground(COR_TEXTO_ESCURO);
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 1.0;
        card.add(lblContexto, gbc);

        JPanel painelThreads = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        painelThreads.setOpaque(false);
        JLabel lblThreads = new JLabel("Threads:");
        lblThreads.setFont(new Font("SansSerif", Font.PLAIN, 13));
        painelThreads.add(lblThreads);
        painelThreads.add(spnThreads);

        gbc.gridx = 1;
        gbc.weightx = 0.0;
        card.add(painelThreads, gbc);

        barraProgresso.setStringPainted(true);
        barraProgresso.setPreferredSize(new Dimension(200, 26));
        barraProgresso.setForeground(COR_BOTAO_VERDE_AGUA);
        barraProgresso.setBackground(Color.WHITE);
        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.gridwidth = 2;
        gbc.weightx = 1.0;
        gbc.insets = new Insets(4, 4, 2, 4);
        card.add(barraProgresso, gbc);

        return card;
    }

    private JPanel criarBarraBotoes() {
        JPanel barra = new JPanel(new BorderLayout());
        barra.setBackground(COR_FUNDO_BRANCO);

        JPanel esquerda = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        esquerda.setOpaque(false);
        esquerda.add(btnSelecionarPasta);

        JPanel direita = new JPanel(new FlowLayout(FlowLayout.RIGHT, 14, 0));
        direita.setOpaque(false);
        direita.add(btnGerar);
        direita.add(btnCancelar);
        direita.add(btnAbrirPasta);

        barra.add(esquerda, BorderLayout.WEST);
        barra.add(direita, BorderLayout.EAST);
        return barra;
    }

    private JPanel criarCardStatus() {
        JPanel card = new JPanel(new BorderLayout(0, 8));
        card.setBackground(COR_CARD_CINZA);
        card.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        JPanel linhaMetricas = new JPanel(new FlowLayout(FlowLayout.LEFT, 28, 0));
        linhaMetricas.setOpaque(false);

        lblStatus.setFont(new Font("SansSerif", Font.BOLD, 13));
        lblStatus.setForeground(COR_STATUS_VERDE);

        lblConcluidos.setFont(new Font("SansSerif", Font.BOLD, 13));
        lblConcluidos.setForeground(COR_CABECALHO_LOG);

        lblFalhas.setFont(new Font("SansSerif", Font.BOLD, 13));
        lblFalhas.setForeground(COR_STATUS_VERDE);

        lblTempo.setFont(new Font("SansSerif", Font.BOLD, 13));
        lblTempo.setForeground(COR_STATUS_VERDE);

        linhaMetricas.add(criarParMetrica("Status:", lblStatus));
        linhaMetricas.add(criarParMetrica("Concluídos:", lblConcluidos));
        linhaMetricas.add(criarParMetrica("Falhas:", lblFalhas));
        linhaMetricas.add(criarParMetrica("Tempo:", lblTempo));

        lblPastaSaida.setFont(new Font("SansSerif", Font.PLAIN, 12));
        lblPastaSaida.setForeground(COR_TEXTO_ESCURO);
        lblPastaSaida.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 0));

        card.add(linhaMetricas, BorderLayout.NORTH);
        card.add(lblPastaSaida, BorderLayout.SOUTH);
        return card;
    }

    private JPanel criarParMetrica(String rotulo, JLabel valor) {
        JPanel par = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        par.setOpaque(false);
        JLabel lbl = new JLabel(rotulo);
        lbl.setFont(new Font("SansSerif", Font.BOLD, 13));
        lbl.setForeground(COR_TEXTO_ESCURO);
        par.add(lbl);
        par.add(valor);
        return par;
    }

    private JPanel criarCardLog() {
        JPanel card = new JPanel(new BorderLayout());
        card.setBackground(COR_CARD_CINZA);

        JPanel cabecalhoLog = new JPanel(new BorderLayout());
        cabecalhoLog.setBackground(COR_CABECALHO_LOG);
        cabecalhoLog.setBorder(BorderFactory.createEmptyBorder(7, 14, 7, 14));

        JLabel lblTituloLog = new JLabel("Log de execução");
        lblTituloLog.setForeground(Color.WHITE);
        lblTituloLog.setFont(new Font("SansSerif", Font.BOLD, 13));
        cabecalhoLog.add(lblTituloLog, BorderLayout.WEST);

        txtLog.setEditable(false);
        txtLog.setLineWrap(true);
        txtLog.setWrapStyleWord(true);
        txtLog.setBackground(COR_CARD_CINZA);
        txtLog.setForeground(COR_TEXTO_ESCURO);
        txtLog.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        txtLog.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));

        JScrollPane scroll = new JScrollPane(txtLog);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(COR_CARD_CINZA);

        card.add(cabecalhoLog, BorderLayout.NORTH);
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private JPanel criarAbaPlaceholder(String titulo, String descricao) {
        JPanel painel = new JPanel(new GridBagLayout());
        painel.setBackground(COR_FUNDO_BRANCO);

        JPanel box = new JPanel();
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.setBackground(COR_CARD_CINZA);
        box.setBorder(BorderFactory.createEmptyBorder(28, 36, 28, 36));

        JLabel lblTitulo = new JLabel(titulo, SwingConstants.CENTER);
        lblTitulo.setAlignmentX(Component.CENTER_ALIGNMENT);
        lblTitulo.setFont(new Font("SansSerif", Font.BOLD, 18));
        lblTitulo.setForeground(COR_TOPO_AZUL_ESCURO);

        JLabel lblDesc = new JLabel(descricao, SwingConstants.CENTER);
        lblDesc.setAlignmentX(Component.CENTER_ALIGNMENT);
        lblDesc.setFont(new Font("SansSerif", Font.PLAIN, 13));
        lblDesc.setForeground(COR_TEXTO_ESCURO);

        box.add(lblTitulo);
        box.add(Box.createVerticalStrut(10));
        box.add(lblDesc);
        painel.add(box);
        return painel;
    }

    private static JButton criarBotaoAcao(String texto) {
        JButton btn = new JButton(texto);
        btn.setBackground(COR_BOTAO_VERDE_AGUA);
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setOpaque(true);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setFont(new Font("SansSerif", Font.BOLD, 13));
        btn.setBorder(BorderFactory.createEmptyBorder(10, 20, 10, 20));
        return btn;
    }

    private void aplicarEstadoBotao(JButton btn, boolean habilitado) {
        btn.setEnabled(habilitado);
        btn.setBackground(habilitado ? COR_BOTAO_VERDE_AGUA : COR_BOTAO_DESABILITADO);
    }

    private void registrarEventos() {
        btnSelecionarPasta.addActionListener(e -> selecionarPastaDestino());
        btnGerar.addActionListener(e -> iniciarGeracao());
        btnCancelar.addActionListener(e -> controller.cancelarGeracao());
        btnAbrirPasta.addActionListener(e -> abrirPastaDestino());

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                tratarFechamentoJanela();
            }
        });
    }

    private void selecionarPastaDestino() {
        if (controller.estaGerando()) {
            return;
        }
        JFileChooser seletor = new JFileChooser(pastaDestino.toAbsolutePath().toFile());
        seletor.setDialogTitle("Selecionar pasta de saída dos boletins");
        seletor.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (seletor.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            pastaDestino = seletor.getSelectedFile().toPath();
            controller = new GeracaoController(this, pastaDestino);
            atualizarTextoPastaSaida();
        }
    }

    private void iniciarGeracao() {
        txtLog.setText("");
        lblConcluidos.setText("0");
        lblFalhas.setText("0");
        lblFalhas.setForeground(COR_STATUS_VERDE);
        lblTempo.setText("00:00:00");
        atualizarTextoPastaSaida();

        int nThreads = (Integer) spnThreads.getValue();
        controller.iniciarGeracao(nThreads);
    }

    private void tratarFechamentoJanela() {
        if (!controller.estaGerando()) {
            encerrarJanela();
            return;
        }

        int escolha = JOptionPane.showConfirmDialog(
                this,
                "A geração de boletins ainda está em andamento. Deseja cancelar e sair?",
                "Confirmar saída",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);

        if (escolha == JOptionPane.YES_OPTION) {
            fecharAoFinalizar = true;
            controller.cancelarGeracao();
        }
    }

    private void encerrarJanela() {
        timerRelogio.stop();
        timerDecorrido.stop();
        dispose();
    }

    private void abrirPastaDestino() {
        if (!Desktop.isDesktopSupported()) {
            mostrarErro("Abertura de pasta não suportada neste ambiente.");
            return;
        }
        try {
            Path dir = pastaDestino.toAbsolutePath().normalize();
            Files.createDirectories(dir);
            Desktop.getDesktop().open(dir.toFile());
        } catch (IOException e) {
            mostrarErro("Não foi possível abrir a pasta de saída.");
        }
    }

    private void carregarContagemAlunos() {
        new SwingWorker<Integer, Void>() {
            @Override
            protected Integer doInBackground() {
                return new AlunoDAO().buscarTodos().size();
            }

            @Override
            protected void done() {
                try {
                    int total = get();
                    lblContexto.setText(FORMATO_INTEIRO.format(total) + " alunos cadastrados");
                } catch (Exception e) {
                    lblContexto.setText("Não foi possível consultar o total de alunos");
                }
            }
        }.execute();
    }

    private void atualizarRelogio() {
        lblRelogio.setText("Hora: " + LocalTime.now().format(FORMATO_HORA));
    }

    private void atualizarTempoDecorrido() {
        long decorridoMs = Math.max(0, System.currentTimeMillis() - inicioGeracaoMs);
        lblTempo.setText(formatarDuracao(decorridoMs));
    }

    private void atualizarTextoPastaSaida() {
        lblPastaSaida.setText("Pasta de saída: " + pastaDestino.toAbsolutePath().normalize());
    }

    private String formatarDuracao(long ms) {
        long totalSegundos = ms / 1000;
        long horas = totalSegundos / 3600;
        long minutos = (totalSegundos % 3600) / 60;
        long segundos = totalSegundos % 60;
        return String.format("%02d:%02d:%02d", horas, minutos, segundos);
    }

    @Override
    public void definirEstado(Estado estado) {
        switch (estado) {
            case OCIOSO -> {
                aplicarEstadoBotao(btnGerar, true);
                aplicarEstadoBotao(btnSelecionarPasta, true);
                aplicarEstadoBotao(btnCancelar, false);
                aplicarEstadoBotao(btnAbrirPasta, true);
                spnThreads.setEnabled(true);
                timerDecorrido.stop();
                if ("Em execução".equals(lblStatus.getText()) || "Cancelando…".equals(lblStatus.getText())) {
                    lblStatus.setText("Pronto");
                    lblStatus.setForeground(COR_STATUS_VERDE);
                }
            }
            case GERANDO -> {
                aplicarEstadoBotao(btnGerar, false);
                aplicarEstadoBotao(btnSelecionarPasta, false);
                aplicarEstadoBotao(btnCancelar, true);
                aplicarEstadoBotao(btnAbrirPasta, false);
                spnThreads.setEnabled(false);
                lblStatus.setText("Em execução");
                lblStatus.setForeground(COR_STATUS_VERDE);
                inicioGeracaoMs = System.currentTimeMillis();
                timerDecorrido.start();
            }
            case CANCELANDO -> {
                aplicarEstadoBotao(btnGerar, false);
                aplicarEstadoBotao(btnSelecionarPasta, false);
                aplicarEstadoBotao(btnCancelar, false);
                aplicarEstadoBotao(btnAbrirPasta, false);
                spnThreads.setEnabled(false);
                lblStatus.setText("Cancelando…");
                lblStatus.setForeground(COR_STATUS_LARANJA);
            }
        }
    }

    @Override
    public void atualizarProgresso(int percentual) {
        barraProgresso.setValue(percentual);
    }

    @Override
    public void adicionarLog(String mensagem) {
        txtLog.append(mensagem + System.lineSeparator());
        limitarLinhasLog();
        txtLog.setCaretPosition(txtLog.getDocument().getLength());
    }

    private void limitarLinhasLog() {
        int linhas = txtLog.getLineCount();
        if (linhas <= MAX_LINHAS_LOG) {
            return;
        }
        Element root = txtLog.getDocument().getDefaultRootElement();
        int linhasParaRemover = linhas - MAX_LINHAS_LOG;
        int offsetFim = root.getElement(linhasParaRemover - 1).getEndOffset();
        try {
            txtLog.getDocument().remove(0, offsetFim);
        } catch (BadLocationException ignored) {
        }
    }

    @Override
    public void mostrarResumo(GeradorBoletimWorker.Resumo resumo, boolean cancelado, Path pastaDestino) {
        timerDecorrido.stop();
        lblConcluidos.setText(FORMATO_INTEIRO.format(resumo.concluidos()));
        lblFalhas.setText(FORMATO_INTEIRO.format(resumo.falhas()));
        lblFalhas.setForeground(resumo.falhas() > 0 ? COR_STATUS_VERMELHO : COR_STATUS_VERDE);
        lblTempo.setText(formatarDuracao(resumo.tempoMs()) + " (" + FORMATO_INTEIRO.format(resumo.tempoMs()) + " ms)");

        lblStatus.setText(cancelado ? "Cancelado" : "Concluído");
        lblStatus.setForeground(cancelado ? COR_STATUS_LARANJA : COR_STATUS_VERDE);

        Path caminhoAbsoluto = pastaDestino.toAbsolutePath().normalize();
        lblPastaSaida.setText("Pasta de saída: " + caminhoAbsoluto);

        adicionarLog(String.format(
                "%s — Concluídos: %d | Falhas: %d | Tempo: %d ms",
                cancelado ? "Geração cancelada" : "Geração concluída",
                resumo.concluidos(),
                resumo.falhas(),
                resumo.tempoMs()));

        if (fecharAoFinalizar) {
            encerrarJanela();
        }
    }

    @Override
    public void mostrarErro(String mensagem) {
        timerDecorrido.stop();
        lblStatus.setText("Erro");
        lblStatus.setForeground(COR_STATUS_VERMELHO);
        adicionarLog("[ERRO] " + mensagem);
        if (fecharAoFinalizar) {
            encerrarJanela();
            return;
        }
        JOptionPane.showMessageDialog(this, mensagem, "Erro", JOptionPane.ERROR_MESSAGE);
    }
}
