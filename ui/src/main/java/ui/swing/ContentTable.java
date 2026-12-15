package ui.swing;

import javax.swing.JTable;
import javax.swing.JViewport;

class ContentTable extends JTable {
    void fitColumns() {
        var headerRenderer = getTableHeader().getDefaultRenderer();
        int spacing = Math.max(12, getIntercellSpacing().width);
        for (int index = 0; index < getColumnCount(); index++) {
            var column = getColumnModel().getColumn(index);
            var header = headerRenderer.getTableCellRendererComponent(
                    this, column.getHeaderValue(), false, false, -1, index);
            int width = header.getPreferredSize().width;
            var renderer = getCellRenderer(0, index);
            for (int row = 0; row < getModel().getRowCount(); row++) {
                var cell = renderer.getTableCellRendererComponent(
                        this, getModel().getValueAt(row, column.getModelIndex()), false, false, row, index);
                width = Math.max(width, cell.getPreferredSize().width);
            }
            int preferredWidth = Math.max(75, width + spacing);
            column.setMinWidth(preferredWidth);
            column.setPreferredWidth(preferredWidth);
        }
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return getParent() instanceof JViewport viewport && getPreferredSize().width <= viewport.getExtentSize().width;
    }
}
