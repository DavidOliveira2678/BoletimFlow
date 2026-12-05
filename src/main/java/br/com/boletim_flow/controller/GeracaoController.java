package br.com.boletim_flow.controller;

import java.nio.file.Path;

import br.com.boletim_flow.controller.GeracaoView.Estado;
import br.com.boletim_flow.worker.GeradorBoletimWorker;

public class GeracaoController {

    private final GeracaoView view;
    private final Path pastaDestino;
    private GeradorBoletimWorker workerAtual;

    public GeracaoController(GeracaoView view, Path pastaDestino) {
        this.view = view;
        this.pastaDestino = pastaDestino;
    }

    public int nThreadsPadrao() {
        return Runtime.getRuntime().availableProcessors();
    }

    public boolean estaGerando() {
        return workerAtual != null;
    }

    public void iniciarGeracao(int nThreads) {
        if (estaGerando()) {
            return;
        }
        if (nThreads < 1) {
            view.mostrarErro("O número de threads deve ser pelo menos 1.");
            return;
        }

        GeradorBoletimWorker worker = new GeradorBoletimWorker(pastaDestino, nThreads, criarListener());

        worker.addPropertyChangeListener(evento -> {
            if ("progress".equals(evento.getPropertyName()) && worker == workerAtual) {
                view.atualizarProgresso((Integer) evento.getNewValue());
            }
        });

        workerAtual = worker;
        view.atualizarProgresso(0);
        view.definirEstado(Estado.GERANDO);
        worker.execute();
    }

    public void cancelarGeracao() {
        if (workerAtual == null) {
            return;
        }
        view.definirEstado(Estado.CANCELANDO);
        workerAtual.solicitarCancelamento();
    }

    private GeradorBoletimWorker.Listener criarListener() {
        return new GeradorBoletimWorker.Listener() {
            @Override
            public void onLog(String mensagem) {
                view.adicionarLog(mensagem);
            }

            @Override
            public void onFinish(GeradorBoletimWorker.Resumo resumo, boolean cancelado) {
                workerAtual = null;
                view.mostrarResumo(resumo, cancelado, pastaDestino);
                view.definirEstado(Estado.OCIOSO);
            }

            @Override
            public void onError(String mensagem) {
                workerAtual = null;
                view.mostrarErro(mensagem);
                view.definirEstado(Estado.OCIOSO);
            }
        };
    }
}