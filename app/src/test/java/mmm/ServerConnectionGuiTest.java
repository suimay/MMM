package mmm;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.SwingUtilities;

/** Exercises the real connection form against an isolated HTTP health endpoint. */
public final class ServerConnectionGuiTest {
  private static void require(boolean value,String message) {if(!value)throw new AssertionError(message);}
  public static void main(String[] args) throws Exception {
    for(String rejected:new String[]{"http://example.com","https://user:pass@example.com",
        "https://example.com?token=secret","https://example.com/#code","bad-address"}) {
      try {ServerConnection.checkAddress(rejected);throw new AssertionError("Accepted: "+rejected);}
      catch(IllegalArgumentException expected) {}
    }
    require(ServerConnection.checkAddress(" https://example.com/api/ ").toString().equals("https://example.com"),"Normalize base URL");
    Path directory=Files.createTempDirectory("mmm-connection-test-");
    HttpServer server=HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(),0),0);
    server.createContext("/api/health",exchange->{
      byte[] reply="{\"status\":\"ok\"}".getBytes(StandardCharsets.UTF_8);
      exchange.sendResponseHeaders(200,reply.length);exchange.getResponseBody().write(reply);exchange.close();
    });server.start();
    AtomicReference<URI> connected=new AtomicReference<>();
    ServerConnection[] view=new ServerConnection[1];
    String endpoint="http://127.0.0.1:"+server.getAddress().getPort();
    try {
      SwingUtilities.invokeAndWait(()->view[0]=new ServerConnection(directory,"",connected::set));
      SwingUtilities.invokeAndWait(()->{view[0].address.setText("http://example.com");view[0].connect.doClick();});
      require(connected.get()==null,"Invalid address cannot open app");
      require(!Files.exists(directory.resolve("server-address.txt")),"Invalid address cannot persist");
      SwingUtilities.invokeAndWait(()->{view[0].address.setText(endpoint);view[0].connect.doClick();});
      long deadline=System.nanoTime()+10_000_000_000L;
      while(connected.get()==null&&System.nanoTime()<deadline)Thread.sleep(30);
      require(URI.create(endpoint).equals(connected.get()),"Successful connection callback");
      require(Files.readString(directory.resolve("server-address.txt")).equals(endpoint),"Remember public address only");
      SwingUtilities.invokeAndWait(()->require(!view[0].isDisplayable(),"Close connection form after success"));
      System.out.println("Server connection address validation, health, GUI and remembered address PASS");
    } finally {SwingUtilities.invokeAndWait(()->view[0].dispose());server.stop(0);}
  }
}
