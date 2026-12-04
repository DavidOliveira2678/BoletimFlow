package br.com.boletim_flow.controller;

import java.nio.file.Path;

import br.com.boletim_flow.worker.GeradorBoletimWorker;

public interface GeracaoView {

    enum Estado { OCIOSO, GERANDO, CANCELANDO }

    void definirEstado(Estado estado);
    void atualizarProgresso(int percentual);
    void adicionarLog(String mensagem);
    void mostrarResumo(GeradorBoletimWorker.Resumo resumo, boolean cancelado, Path pastaDestino);
    void mostrarErro(String mensagem);
}