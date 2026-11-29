package mmm;

import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.util.*;
import java.util.concurrent.TimeUnit;
import mmm.Model.*;

/** Opt-in integration test. Use only a disposable shared server, never a personal database. */
public final class CloudflareSmokeTest {
  private static MusicService service(String address) {
    return new MusicService(new RemoteRepository(URI.create(address)),Clock.systemUTC(),false);
  }
  private static void require(boolean value,String message) {
    if(!value) throw new AssertionError(message);
  }
  private static void signup(MusicService service,String id,String password) throws Exception {
    service.register(id,id,password.toCharArray(),password.toCharArray());
    service.login(id,password.toCharArray());
  }
  private static Phrase phrase(MusicService service,String song,int version,int instrument,int pitch) {
    return new Phrase(song,service.user(),service.today(),version,90,instrument,"tunnel test",
        List.of(new NoteEvent(0,480,pitch,90)));
  }
  public static void main(String[] args) throws Exception {
    if(args.length==2 && args[0].equals("--guest")) {
      // Credentials and the invitation travel through stdin, never the command line or output.
      BufferedReader input=new BufferedReader(new InputStreamReader(System.in,StandardCharsets.UTF_8));
      String id=input.readLine(),password=input.readLine(),code=input.readLine(),song=input.readLine();
      MusicService guest=service(args[1]);signup(guest,id,password);
      require(guest.join(code).id().equals(song),"Invitation must return the exact room");
      require(guest.phrases(song).size()==1,"Guest must read the owner's record");
      guest.save(phrase(guest,song,0,33,40));
      require(guest.participants(song).size()==2,"Both members must be visible");
      guest.logout();System.out.println("Guest HTTPS join/read/save PASS");return;
    }
    if(args.length!=1) throw new IllegalArgumentException("Supply a disposable tunnel HTTPS address");
    require(args[0].startsWith("https://"),"Public HTTPS is required");
    ServerConnection.checkHealth(ServerConnection.checkAddress(args[0]));
    String suffix=UUID.randomUUID().toString().replace("-","").substring(0,12);
    String ownerId="owner_"+suffix,guestId="guest_"+suffix,password=UUID.randomUUID().toString();
    MusicService owner=service(args[0]);signup(owner,ownerId,password);
    Song song=owner.create("Tunnel integration",true,90,0);
    Phrase first=owner.save(phrase(owner,song.id(),0,0,60));
    require(first.version()==1,"Initial save version");
    String invite=owner.invite(song.id());
    Process guest=new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java").toString(),
        "-ea","-Djava.awt.headless=true","-cp",System.getProperty("java.class.path"),
        CloudflareSmokeTest.class.getName(),"--guest",args[0]).redirectErrorStream(true).start();
    try(Writer input=new OutputStreamWriter(guest.getOutputStream(),StandardCharsets.UTF_8)) {
      input.write(String.join("\n",guestId,password,invite,song.id())+"\n");
    }
    if(!guest.waitFor(90,TimeUnit.SECONDS)) {guest.destroyForcibly();throw new AssertionError("Guest timed out");}
    String output=new String(guest.getInputStream().readAllBytes(),StandardCharsets.UTF_8);
    require(guest.exitValue()==0,output);System.out.print(output);
    List<Phrase> shared=owner.phrases(song.id());
    require(shared.size()==2,"Owner must see both independently saved records");
    require(shared.stream().anyMatch(p->p.author().equals(guestId)&&p.instrument()==33),"Guest bass record");
    Phrase revised=owner.save(phrase(owner,song.id(),first.version(),0,64));
    require(revised.version()==2,"HTTPS revision version");
    owner.logout();owner.login(ownerId,password.toCharArray());
    require(owner.phrases(song.id()).size()==2,"Records survive re-login");
    try {owner.join("MMM-invalid-test");throw new AssertionError("Invalid invitation accepted");}
    catch(RemoteRepository.RemoteException expected) {require(expected.status>=400,"Invalid invite status");}
    owner.logout();
    System.out.println("Owner HTTPS signup/login/create/invite/shared read/update/re-login PASS");
    System.out.println("Cloudflare public HTTPS integration PASS (two independent JVM clients)");
  }
}
