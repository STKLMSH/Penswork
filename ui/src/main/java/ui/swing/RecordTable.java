package ui.swing;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Pattern;

import static ui.swing.SwingStyle.*;

final class RecordTable<T> extends ContentTable {
    private final DefaultTableModel rows;
    private final TableRowSorter<DefaultTableModel> sorter;
    private final Function<T, Object[]> values;
    private Predicate<T> filter = row -> true;
    private String searchText = "";
    private List<T> records = List.of();

    RecordTable(String[] headers, Function<T, Object[]> values) {
        this.values = values;
        rows = new DefaultTableModel(headers, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        sorter = new TableRowSorter<>(rows);
        setModel(rows);
        setRowSorter(sorter);
        setRowHeight(40);
        setFillsViewportHeight(true);
        setShowVerticalLines(false);
        setGridColor(BORDER);
        setSelectionBackground(TINT);
        setSelectionForeground(TEXT);
        setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        getTableHeader().setReorderingAllowed(false);
        var plain = new DefaultTableCellRenderer();
        plain.putClientProperty("html.disable", true);
        setDefaultRenderer(Object.class, plain);
        fitColumns();
    }

    void showRecords(List<T> records) {
        rows.setRowCount(0);
        this.records = List.copyOf(records);
        this.records.forEach(value -> rows.addRow(values.apply(value)));
        fitColumns();
        if (getRowCount() > 0) setRowSelectionInterval(0, 0);
    }

    T selected() {
        int row = getSelectedRow();
        return row < 0 ? null : records.get(convertRowIndexToModel(row));
    }

    void filterBy(Predicate<T> predicate) {
        filter = predicate;
        updateFilter();
    }

    private void updateFilter() {
        var search = RowFilter.<DefaultTableModel, Integer>regexFilter(
                "(?iu)" + Pattern.quote(searchText));
        sorter.setRowFilter(new RowFilter<>() {
            @Override
            public boolean include(Entry<? extends DefaultTableModel, ? extends Integer> row) {
                return filter.test(records.get(row.getIdentifier())) && search.include(row);
            }
        });
    }

    JTextField search() {
        var field = loginField("Поиск по списку");
        field.setPreferredSize(new java.awt.Dimension(220, 48));
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent event) { filter(); }
            @Override public void removeUpdate(DocumentEvent event) { filter(); }
            @Override public void changedUpdate(DocumentEvent event) { filter(); }

            private void filter() {
                searchText = field.getText().strip();
                updateFilter();
            }
        });
        return field;
    }
}
