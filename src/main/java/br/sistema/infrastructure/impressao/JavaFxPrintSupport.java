package br.sistema.infrastructure.impressao;

import javafx.application.Platform;
import javafx.print.PageLayout;
import javafx.print.PageOrientation;
import javafx.print.Paper;
import javafx.print.Printer;
import javafx.print.PrinterJob;
import javafx.scene.Node;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;

public final class JavaFxPrintSupport {

    private static final double MM_TO_POINTS = 2.83465;

    private JavaFxPrintSupport() {
    }

    public static void imprimirNode(Node layout, double widthMm, boolean showDialog) {
        Runnable printTask = () -> {
            PrinterJob job = PrinterJob.createPrinterJob();
            if (job == null) {
                return;
            }
            try {
                Printer printer = job.getPrinter();
                double widthPoints = widthMm * MM_TO_POINTS;
                PageLayout layoutPage = printer.createPageLayout(
                        Paper.A4,
                        PageOrientation.PORTRAIT,
                        0, 0, widthPoints, Paper.A4.getHeight());
                if (showDialog && !job.showPrintDialog(layout.getScene() != null ? layout.getScene().getWindow() : null)) {
                    return;
                }
                if (job.printPage(layoutPage, layout)) {
                    job.endJob();
                }
            } catch (RuntimeException ignored) {
                // operador cancelou ou driver indisponível
            }
        };
        if (Platform.isFxApplicationThread()) {
            printTask.run();
            return;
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
        }
        if (error.get() != null) {
            throw new IllegalStateException("Falha na impressão", error.get());
        }
    }
}
