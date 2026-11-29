package mmm;

import java.awt.*;
import java.awt.event.*;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.concurrent.CancellationException;
import java.util.function.Consumer;
import javax.swing.*;
import static mmm.WireJson.*;

/** Connects to the shared server before opening an account; stores only its public address. */
public final class ServerConnection extends JFrame {
  final JTextField address = new JTextField(42);
  final JButton connect = Theme.primary("이 서버에 연결", this::connect);
  final JLabel status = Theme.muted("호스트가 전달한 HTTPS 서버 주소를 입력하세요.");
  private final Path remembered;
  private final Consumer<URI> open;
  private SwingWorker<URI,Void> worker;

  public ServerConnection(Path remoteDirectory, String initial, Consumer<URI> open) {
    super("MMM · 공동 서버에 연결");
    this.remembered = remoteDirectory.resolve("server-address.txt");
    this.open = open;
    setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    setMinimumSize(new Dimension(650,320)); setSize(740,350); setLocationRelativeTo(null);
    JPanel content = Theme.page("connect", "같은 서버에서, 함께 만들어요.",
        "서버 주소로 연결한 뒤 가입하거나 로그인하고 초대 코드를 입력하세요.");
    JPanel fields = Theme.column();
    fields.add(Theme.label("서버 주소",15)); fields.add(Box.createVerticalStrut(10));
    address.setName("shared-server-address");
    address.setToolTipText("https:// 로 시작하는 서버 주소 · 로컬 개발에서는 localhost HTTP도 사용 가능");
    fields.add(address); fields.add(Box.createVerticalStrut(12)); fields.add(status);
    fields.add(Box.createVerticalStrut(8));
    fields.add(Theme.muted("초대 코드는 이곳에서 연결한 서버의 곡 보관함에서 입력합니다."));
    content.add(fields);
    content.add(Theme.row(connect,Theme.button("취소",this::dispose)),BorderLayout.SOUTH);
    Theme.prepare(content); setContentPane(content);
    try { if(initial == null || initial.isBlank()) initial=Files.readString(remembered).strip(); }
    catch(Exception ignored) {}
    address.setText(initial == null ? "" : initial);
    address.addActionListener(e -> connect());
    getRootPane().setDefaultButton(connect);
    addWindowListener(new WindowAdapter() {
      public void windowClosed(WindowEvent e) { if(worker != null) worker.cancel(true); }
    });
    setVisible(true);
  }

  public static URI checkAddress(String value) {
    try { return RemoteRepository.normalizeEndpoint(URI.create(value.strip())); }
    catch(IllegalArgumentException e) { throw new IllegalArgumentException("HTTPS 서버 주소를 확인하세요. 초대 코드는 다음 화면에서 입력해요."); }
  }

  public static void checkHealth(URI endpoint) throws Exception {
    try(HttpClient client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5))
        .followRedirects(HttpClient.Redirect.NEVER).build()) {
      HttpRequest request=HttpRequest.newBuilder(endpoint.resolve("/api/health")).timeout(Duration.ofSeconds(8)).GET().build();
      HttpResponse<String> reply=client.send(request,HttpResponse.BodyHandlers.ofString());
      if(reply.statusCode()!=200 || !"ok".equals(string(object(read(reply.body())),"status")))
        throw new IllegalStateException("MMM 서버가 응답하지 않았습니다.");
    }
  }

  private void connect() {
    if(worker != null && !worker.isDone()) return;
    final URI endpoint;
    try { endpoint=checkAddress(address.getText()); }
    catch(IllegalArgumentException e) { status.setText(e.getMessage());return; }
    connect.setEnabled(false); address.setEditable(false); status.setText("서버 연결을 확인하고 있어요…");
    worker=new SwingWorker<>() {
      protected URI doInBackground() throws Exception {
        checkHealth(endpoint);
        if(isCancelled()) throw new CancellationException();
        Files.createDirectories(remembered.getParent());
        Files.writeString(remembered,endpoint.toString());
        return endpoint;
      }
      protected void done() {
        if(!isDisplayable() || isCancelled()) return;
        try { URI connected=get();dispose();open.accept(connected); }
        catch(Exception e) {
          status.setText("연결하지 못했어요. 호스트가 공유 창을 열어뒀는지, 최신 주소인지 확인하세요.");
          connect.setEnabled(true);address.setEditable(true);
        }
      }
    };
    worker.execute();
  }
}
