import bootstrap.ConsoleApp;

import java.nio.charset.Charset;

void main() {
    Charset charset = Charset.forName(
            System.getProperty("stdout.encoding", Charset.defaultCharset().name()));
    ConsoleApp.create(System.in, System.out, charset).run();
}