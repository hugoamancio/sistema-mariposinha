package br.sistema.infrastructure.impressao;

import javafx.application.Platform;
import javafx.print.PageLayout;
import javafx.print.PageOrientation;
import javafx.print.Paper;
import javafx.print.Printer;
import javafx.print.PrinterJob;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.transform.Scale;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

public final class JavaFxPrintSupport {

    private static final double MM_TO_POINTS = 2.83465;
    /** Margem mínima vertical, em pontos (~7 mm), para o conteúdo não encostar na borda. */
    private static final double MARGEM_VERTICAL = 20;

    private JavaFxPrintSupport() {
    }

    /**
     * Imprime {@code layout} em uma página.
     *
     * @param widthMm largura útil desejada (mm). Usado para etiquetas térmicas
     *                estreitas; o conteúdo é centralizado horizontalmente na folha.
     * @return {@code true} se o trabalho foi enviado à impressora; {@code false}
     *         se o operador cancelou ou se não há impressora disponível.
     * @throws IllegalStateException em falha real de impressão (driver, papel,
     *                               layout inválido) — nunca silenciosamente.
     */
    public static boolean imprimirNode(Node layout, double widthMm, boolean showDialog) {
        AtomicBoolean impresso = new AtomicBoolean(false);
        Runnable printTask = () -> impresso.set(executarImpressao(layout, widthMm, showDialog));

        if (Platform.isFxApplicationThread()) {
            printTask.run();
            return impresso.get();
        }

        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> error = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                printTask.run();
            } catch (Throwable t) {
                error.set(t);
            } finally {
                latch.countDown();
            }
        });
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
        Throwable failure = error.get();
        if (failure != null) {
            throw new IllegalStateException(
                    "Falha na impressão: " + mensagem(failure), failure);
        }
        return impresso.get();
    }

    private static boolean executarImpressao(Node layout, double widthMm, boolean showDialog) {
        PrinterJob job = PrinterJob.createPrinterJob();
        if (job == null) {
            // Nenhuma impressora instalada: não é erro de programa, mas o chamador
            // precisa saber que nada foi impresso.
            return false;
        }
        Printer printer = job.getPrinter();
        PageLayout pageLayout = montarPageLayout(printer, widthMm);

        if (showDialog && !job.showPrintDialog(janelaDe(layout))) {
            job.endJob();
            return false;
        }
        // O diálogo pode ter trocado o papel/impressora escolhidos pelo operador.
        PageLayout efetivo = job.getJobSettings().getPageLayout() != null
                ? job.getJobSettings().getPageLayout()
                : pageLayout;

        Node imprimivel = prepararParaImpressao(layout, efetivo);
        if (!job.printPage(efetivo, imprimivel)) {
            throw new IllegalStateException("A impressora recusou a página");
        }
        job.endJob();
        return true;
    }

    /**
     * Monta o layout da página.
     *
     * <p>Historicamente esta chamada passava a largura da etiqueta na posição da
     * margem superior e a altura da folha na margem inferior. A soma das margens
     * excedia a altura do papel, {@code createPageLayout} lançava
     * {@code IllegalArgumentException} e a exceção era engolida — nada era
     * impresso, sem qualquer mensagem. Aqui as margens são calculadas de fato:
     * laterais que centralizam a largura pedida, verticais fixas e pequenas.
     */
    private static PageLayout montarPageLayout(Printer printer, double widthMm) {
        Paper paper = Paper.A4;
        double larguraPapel = paper.getWidth();
        double alturaPapel = paper.getHeight();

        double larguraDesejada = widthMm > 0 ? widthMm * MM_TO_POINTS : larguraPapel;
        larguraDesejada = Math.min(larguraDesejada, larguraPapel);

        double margemLateral = Math.max(0, (larguraPapel - larguraDesejada) / 2);
        double margemVertical = Math.min(MARGEM_VERTICAL, Math.max(0, (alturaPapel - 1) / 2));

        return printer.createPageLayout(
                paper,
                PageOrientation.PORTRAIT,
                margemLateral,
                margemLateral,
                margemVertical,
                margemVertical);
    }

    /**
     * Garante que o nó tenha cena (para o CSS ser aplicado) e o reduz, se
     * necessário, até caber na área imprimível — evitando conteúdo cortado.
     */
    private static Node prepararParaImpressao(Node layout, PageLayout pageLayout) {
        if (layout.getScene() == null) {
            Group raiz = new Group(layout);
            new Scene(raiz);
            raiz.applyCss();
            raiz.layout();
        } else {
            layout.applyCss();
        }

        double largura = layout.getBoundsInParent().getWidth();
        double altura = layout.getBoundsInParent().getHeight();
        double dispX = pageLayout.getPrintableWidth();
        double dispY = pageLayout.getPrintableHeight();
        if (largura <= 0 || altura <= 0 || dispX <= 0 || dispY <= 0) {
            return layout;
        }

        double fator = Math.min(dispX / largura, dispY / altura);
        if (fator < 1) {
            layout.getTransforms().add(new Scale(fator, fator));
        }
        return layout;
    }

    private static javafx.stage.Window janelaDe(Node layout) {
        return layout.getScene() != null ? layout.getScene().getWindow() : null;
    }

    private static String mensagem(Throwable t) {
        return t.getMessage() != null && !t.getMessage().isBlank()
                ? t.getMessage()
                : t.getClass().getSimpleName();
    }
}
