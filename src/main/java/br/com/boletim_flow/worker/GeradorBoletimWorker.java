package br.com.boletim_flow.worker;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletionService;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.SwingWorker;

import br.com.boletim_flow.data.AlunoDAO;
import br.com.boletim_flow.entity.Aluno;
import br.com.boletim_flow.task.GeradorBoletimTask;

public class GeradorBoletimWorker extends SwingWorker<GeradorBoletimWorker.Resumo, String> {

    private static final Logger LOG = Logger.getLogger(GeradorBoletimWorker.class.getName());

    public record Resumo(int total, int concluidos, int falhas, long tempoMs) {}

    public interface Listener {
        void onLog(String mensagem);
        void onFinish(Resumo resumo, boolean cancelado);
        void onError(String mensagem);
    }

    private final Path pastaDestino;
    private final int nThreads;
    private final Listener listener;

    private final AtomicBoolean cancelamentoSolicitado = new AtomicBoolean(false);

    private final AtomicInteger concluidos = new AtomicInteger();
    private final AtomicInteger falhas = new AtomicInteger();
    private volatile int total;
    private volatile long tempoMs;

    public GeradorBoletimWorker(Path pastaDestino, int nThreads, Listener listener) {
        this.pastaDestino = pastaDestino;
        this.nThreads = nThreads;
        this.listener = listener;
    }

    public void solicitarCancelamento() {
        cancelamentoSolicitado.set(true);
    }

    @Override
    protected Resumo doInBackground() {
        long inicio = System.nanoTime();
        ExecutorService executor = Executors.newFixedThreadPool(nThreads);
        List<Future<Path>> futuros = new ArrayList<>();

        try {
            List<Aluno> alunos = new AlunoDAO().buscarTodos();
            total = alunos.size();
            if (total == 0) {
                return resumo();
            }

            CompletionService<Path> conclusao = new ExecutorCompletionService<>(executor);
            for (Aluno aluno : alunos) {
                futuros.add(conclusao.submit(new GeradorBoletimTask(aluno, pastaDestino)));
            }

            int processados = 0;
            while (processados < total) {
                if (cancelamentoSolicitado.get()) {
                    break;
                }

                Future<Path> futuro = conclusao.poll(100, TimeUnit.MILLISECONDS);
                if (futuro == null) {
                    continue;
                }
                processados++;

                try {
                    futuro.get();
                    concluidos.incrementAndGet();
                } catch (ExecutionException e) {
                    falhas.incrementAndGet();
                    LOG.log(Level.SEVERE, "Falha ao gerar boletim", e.getCause());
                    publish(mensagemParaUsuario(e.getCause()));
                }
                setProgress((concluidos.get() + falhas.get()) * 100 / total);
            }

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            cancelamentoSolicitado.set(true);
        } finally {
            if (cancelamentoSolicitado.get()) {
                futuros.forEach(f -> f.cancel(false));
            }
            executor.shutdown();
            aguardarEncerramento(executor);
            tempoMs = (System.nanoTime() - inicio) / 1_000_000;
        }

        return resumo();
    }

    @Override
    protected void process(List<String> mensagens) {
        mensagens.forEach(listener::onLog);
    }

    @Override
    protected void done() {
        try {
            Resumo resumo = get();
            listener.onFinish(resumo, cancelamentoSolicitado.get());
        } catch (CancellationException e) {
            listener.onFinish(resumo(), true);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException e) {
            LOG.log(Level.SEVERE, "Falha inesperada na geração em lote", e.getCause());
            listener.onError("Não foi possível concluir a geração dos boletins.");
        }
    }

    private void aguardarEncerramento(ExecutorService executor) {
        try {
            if (!executor.awaitTermination(30, TimeUnit.SECONDS)) {
                LOG.warning("O pool de threads não encerrou em 30 segundos.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private Resumo resumo() {
        return new Resumo(total, concluidos.get(), falhas.get(), tempoMs);
    }

    private String mensagemParaUsuario(Throwable causa) {
        String msg = causa == null ? null : causa.getMessage();
        return (msg == null || msg.isBlank()) ? "Falha ao gerar um boletim." : msg;
    }
}
