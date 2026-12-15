package ui.swing;

import java.io.IOException;

@FunctionalInterface
interface WorkspaceAction {
    void run(TcpSession session) throws IOException;
}
