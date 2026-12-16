package br.com.boletim_flow.task;

import java.nio.file.Path;
import java.util.concurrent.Callable;

import br.com.boletim_flow.data.BoletimDAO;
import br.com.boletim_flow.entity.Aluno;
import br.com.boletim_flow.entity.Boletim;
import br.com.boletim_flow.utils.BoletimPdfGenerator;

public class GeradorBoletimTask implements Callable<Path> {
	private final Aluno aluno;
	private final Path pastaDestino;
	private final BoletimDAO boletimDAO = new BoletimDAO();
	
	public GeradorBoletimTask(Aluno aluno, Path pastaDestino) {
		this.aluno = aluno;
		this.pastaDestino = pastaDestino;
	}

	@Override
	public Path call() throws Exception {
		verificarCancelamento();
		
		Boletim boletim =  boletimDAO.montarBoletim(aluno);
		
		verificarCancelamento();
		
		return BoletimPdfGenerator.gerarPdf(boletim, pastaDestino);
	}
	
	private void verificarCancelamento() throws InterruptedException{
		if(Thread.currentThread().isInterrupted()) throw new InterruptedException("Thread está interrompida!");
	}

}
