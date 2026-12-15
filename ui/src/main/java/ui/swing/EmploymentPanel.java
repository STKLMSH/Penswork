package ui.swing;

import model.EmploymentHistoryView;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.io.File;
import java.nio.file.Files;
import java.util.Locale;
import java.util.concurrent.ExecutionException;

import static ui.swing.SwingStyle.*;

final class EmploymentPanel extends JPanel {
    private final JButton download = button("Скачать PDF", true);
    private final JLabel duration = label("—", 46, Font.BOLD, PRIMARY);
    private final DefaultTableModel rows = new DefaultTableModel(EmploymentPresentation.HEADERS.toArray(), 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final ContentTable table = new ContentTable();
    private EmploymentHistoryView current;
    private boolean saving;

    EmploymentPanel() {
        super(new BorderLayout(24, 0));
        setOpaque(false);
        download.setEnabled(false);
        download.addActionListener(event -> downloadPdf());

        var records = card(new BorderLayout(0, 16), Color.WHITE, 24);
        records.add(label("Записи о работе", 24, Font.BOLD, TEXT), BorderLayout.NORTH);
        table.setModel(rows);
        table.setRowHeight(44);
        table.setFillsViewportHeight(true);
        table.setShowVerticalLines(false);
        table.setGridColor(BORDER);
        table.setSelectionBackground(TINT);
        table.setSelectionForeground(TEXT);
        table.getTableHeader().setReorderingAllowed(false);
        var plainText = new DefaultTableCellRenderer();
        plainText.putClientProperty("html.disable", true);
        table.setDefaultRenderer(Object.class, plainText);
        table.fitColumns();
        var scroll = new JScrollPane(table);
        scroll.setBorder(null);
        scroll.setPreferredSize(new Dimension(560, 230));
        records.add(scroll);
        add(records);

        var summary = card(new GridBagLayout(), TINT, 24);
        var center = transparent(null);
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));
        var caption = label("Страховой стаж", 20, Font.BOLD, TEXT);
        caption.setAlignmentX(CENTER_ALIGNMENT);
        duration.setAlignmentX(CENTER_ALIGNMENT);
        center.add(caption);
        center.add(Box.createVerticalStrut(12));
        center.add(duration);
        var centeredSummary = transparent(new GridBagLayout());
        centeredSummary.add(center);
        var summarySize = transparent(new BorderLayout());
        summarySize.add(Box.createHorizontalStrut(252), BorderLayout.NORTH);
        summarySize.add(Box.createVerticalStrut(156), BorderLayout.WEST);
        summarySize.add(centeredSummary);
        summary.add(summarySize);
        var summaryColumn = transparent(new BorderLayout());
        summaryColumn.add(summary, BorderLayout.NORTH);
        add(summaryColumn, BorderLayout.EAST);
    }

    JButton downloadButton() {
        return download;
    }

    void reset() {
        current = null;
        rows.setRowCount(0);
        table.fitColumns();
        duration.setText("—");
        download.setEnabled(false);
    }

    void showHistory(EmploymentHistoryView history) {
        current = history;
        rows.setRowCount(0);
        for (var entry : history.records()) {
            rows.addRow(EmploymentPresentation.columns(entry).toArray());
        }
        table.fitColumns();
        String elapsed = EmploymentPresentation.duration(history.insuranceMonths());
        duration.setFont(font(history.insuranceMonths() % 12 == 0 ? 46 : 26, Font.BOLD));
        duration.setText(elapsed);
        download.setEnabled(!saving);
    }

    private void downloadPdf() {
        if (current == null || saving) {
            return;
        }
        var chooser = new JFileChooser();
        chooser.setDialogTitle("Сохранить трудовую книжку");
        chooser.setFileFilter(new FileNameExtensionFilter("Документ PDF (*.pdf)", "pdf"));
        chooser.setSelectedFile(new File("Employment-Record.pdf"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        var file = chooser.getSelectedFile();
        if (!file.getName().toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            file = new File(file.getParentFile(), file.getName() + ".pdf");
        }
        var destination = file.toPath();
        boolean overwrite = Files.exists(destination);
        if (overwrite && JOptionPane.showConfirmDialog(this, "Заменить существующий PDF?",
                "Сохранение PDF", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        if (current == null || !isShowing()) {
            return;
        }

        var snapshot = current;
        saving = true;
        download.setEnabled(false);
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                EmploymentPdf.save(destination, snapshot, overwrite);
                return null;
            }

            @Override
            protected void done() {
                saving = false;
                download.setEnabled(current != null);
                try {
                    get();
                    if (isShowing()) {
                        JOptionPane.showMessageDialog(EmploymentPanel.this, "PDF сохранён",
                                "Трудовая книжка", JOptionPane.INFORMATION_MESSAGE);
                    }
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException error) {
                    System.getLogger(EmploymentPanel.class.getName()).log(System.Logger.Level.WARNING,
                            "Не удалось сохранить PDF", error.getCause());
                    if (isShowing()) {
                        JOptionPane.showMessageDialog(EmploymentPanel.this,
                                "Не удалось сохранить PDF",
                                "Трудовая книжка", JOptionPane.ERROR_MESSAGE);
                    }
                }
            }
        }.execute();
    }
}
