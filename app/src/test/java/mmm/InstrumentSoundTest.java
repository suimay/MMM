package mmm;

import java.time.*;
import java.util.*;
import java.util.List;
import javax.sound.midi.*;
import javax.swing.*;
import mmm.Model.*;

public final class InstrumentSoundTest {
  private static int checks;
  private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);checks++;}
  private static Phrase phrase(int program,int pitch){return new Phrase("sound","tester",LocalDate.of(2026,11,16),0,90,program,"",List.of(new NoteEvent(0,120,pitch,100)));}
  private static List<ShortMessage> notes(Sequence sequence) {
    List<ShortMessage> result=new ArrayList<>();for(Track track:sequence.getTracks())for(int i=0;i<track.size();i++)
      if(track.get(i).getMessage() instanceof ShortMessage m && m.getCommand()==ShortMessage.NOTE_ON)result.add(m);
    return result;
  }
  private static void send(MidiEngine.PlaybackRouter router,int command,int channel,int a,int b) throws Exception {
    ShortMessage message=new ShortMessage();message.setMessage(command,channel,a,b);router.send(message,-1);
  }
  private static void drum(MidiEngine.PlaybackRouter router,int channel,int pitch) throws Exception {
    send(router,ShortMessage.CONTROL_CHANGE,channel,0,120);send(router,ShortMessage.PROGRAM_CHANGE,channel,0,0);send(router,ShortMessage.NOTE_ON,channel,pitch,100);
  }
  public static void main(String[] args) throws Exception {
    check(Arrays.equals(MMM.PROGRAMS,new int[]{0,4,81,12,24,27,33,40,43,46,73,56,128,107,53}) && MMM.INSTRUMENT_NAMES.length==MMM.PROGRAMS.length,"Instruments are grouped: keys, guitars and bass, strings, winds, drums, gayageum, voice");
    // One 보컬 entry carries its sound: 아 우 뚜 두 stay programs 52-55 in the record
    JComboBox<String> voiceBox=new JComboBox<>(MMM.INSTRUMENT_NAMES);MMM.selectInstrument(voiceBox,54);
    check(MMM.instrumentProgram(voiceBox)==54&&voiceBox.getItemCount()==MMM.PROGRAMS.length&&MMM.INSTRUMENT_NAMES[voiceBox.getSelectedIndex()].equals("보컬"),"보컬 뚜 opens as the single 보컬 entry and keeps 뚜");
    VoiceSurface singer=new VoiceSurface(x->{},x->{},p->{});singer.setSize(1000,400);
    check(singer.keyDown(java.awt.event.KeyEvent.VK_3)&&singer.program()==54&&singer.keyDown('A')&&singer.shownPitch()==60,"Voice: key 3 picks 뚜, A sings C4");
    // Voice: sung 아 우 뚜 두 samples are loaded over programs 52-55
    javax.sound.midi.Soundbank sung=SoundLibrary.voice();
    check(sung!=null&&sung.getInstruments().length==4&&java.util.Arrays.stream(sung.getInstruments()).allMatch(i->SoundLibrary.isVoice(i.getPatch().getProgram())&&i.getPatch().getBank()==0),"Voice soundfont holds 아 우 뚜 두 on programs 52-55");
    for(int p:MMM.PROGRAMS)check(!ArtAssets.instrumentName(p).startsWith("MIDI 악기"),"Every listed instrument has a Korean name "+p);
    check(ArtAssets.instrumentName(33).equals("베이스") && ArtAssets.instrumentName(128).equals("드럼"),"Instrument names match sounds");
    Sequence exported=MidiEngine.sequence(List.of(new MidiEngine.Part(phrase(128,36),0,2,100),new MidiEngine.Part(phrase(33,28),0,3,100)),1920);
    List<ShortMessage> events=notes(exported);
    check(events.stream().anyMatch(m->m.getChannel()==9&&m.getData1()==36),"Drum exports use GM percussion channel");
    check(events.stream().anyMatch(m->m.getChannel()==3&&m.getData1()==28),"Bass retains melodic member channel");
    List<ShortMessage> messages=new ArrayList<>();Receiver target=new Receiver(){public void send(MidiMessage message,long stamp){if(message instanceof ShortMessage m)messages.add((ShortMessage)m.clone());}public void close(){}};
    MidiEngine.PlaybackRouter router=new MidiEngine.PlaybackRouter(target);
    router.configure(List.of(new MidiEngine.Part(phrase(128,36),0,0,100),new MidiEngine.Part(phrase(128,38),0,1,100),new MidiEngine.Part(phrase(33,28),0,2,100)),Map.of(0,100,1,50,2,100),80,0);
    drum(router,0,36);drum(router,1,38);send(router,ShortMessage.CONTROL_CHANGE,2,0,0);send(router,ShortMessage.PROGRAM_CHANGE,2,33,0);send(router,ShortMessage.NOTE_ON,2,28,100);
    check(messages.stream().anyMatch(m->m.getCommand()==ShortMessage.NOTE_ON&&m.getChannel()==9&&m.getData1()==36&&m.getData2()==80),"Live kick uses percussion and master level");
    check(messages.stream().anyMatch(m->m.getCommand()==ShortMessage.NOTE_ON&&m.getChannel()==9&&m.getData1()==38&&m.getData2()==40),"Second drummer has independent level");
    check(messages.stream().anyMatch(m->m.getCommand()==ShortMessage.PROGRAM_CHANGE&&m.getChannel()==2&&m.getData1()==33),"Live bass selects fingered bass voice");
    int before=messages.size();router.level(0,0);
    check(messages.subList(before,messages.size()).stream().noneMatch(m->m.getCommand()==ShortMessage.NOTE_OFF&&m.getData1()==38),"Muting one drummer leaves the other drummer sounding");
    long count=messages.stream().filter(m->m.getCommand()==ShortMessage.NOTE_ON).count();drum(router,0,36);
    check(messages.stream().filter(m->m.getCommand()==ShortMessage.NOTE_ON).count()==count,"Muted drummer does not trigger hits");
    router.level(0,100);drum(router,0,36);
    check(messages.stream().filter(m->m.getCommand()==ShortMessage.NOTE_ON).count()==count+1,"Drummer can be unmuted during playback");
    router.clearVoices();messages.clear();drum(router,0,38);drum(router,1,38);send(router,ShortMessage.NOTE_OFF,0,38,0);
    check(messages.stream().noneMatch(m->m.getCommand()==ShortMessage.NOTE_OFF),"Shared drum note ownership prevents premature release");
    send(router,ShortMessage.NOTE_OFF,1,38,0);
    check(messages.stream().filter(m->m.getCommand()==ShortMessage.NOTE_OFF).count()==1,"Last drummer releases the shared note once");
    JComboBox<String> choices=new JComboBox<>(MMM.INSTRUMENT_NAMES);MMM.selectInstrument(choices,10);
    check(MMM.instrumentProgram(choices)==10 && choices.getItemCount()==MMM.PROGRAMS.length+1,"Legacy music-box records preserve their original sound");
    Piano marimba=new Piano(()->false,x->{},x->{});marimba.setSize(1100,160);marimba.setMarimba(true);
    java.lang.reflect.Method at=Piano.class.getDeclaredMethod("physicalAt",java.awt.Point.class),
        front=Piano.class.getDeclaredMethod("whiteBounds",int.class),back=Piano.class.getDeclaredMethod("blackBounds",int.class);
    at.setAccessible(true);front.setAccessible(true);back.setAccessible(true);
    java.awt.Rectangle c4=(java.awt.Rectangle)front.invoke(marimba,0),c5=(java.awt.Rectangle)front.invoke(marimba,7),cs4=(java.awt.Rectangle)back.invoke(marimba,0);
    check((int)at.invoke(marimba,new java.awt.Point((int)c4.getCenterX(),(int)c4.getCenterY()))==marimba.firstPitch()
        && (int)at.invoke(marimba,new java.awt.Point((int)cs4.getCenterX(),(int)cs4.getCenterY()))==marimba.firstPitch()+1,"Marimba bars play the pitch drawn on them (front naturals, back sharps)");
    check(c4.height>c5.height && cs4.y+cs4.height<=c4.y,"Marimba bars get shorter going up and the sharp row sits behind the naturals");
    // Trumpet (B-flat, written pitch): open C4 G4 C5 E5 G5 C6 · 2: B3 F#4 B4 D#5 F#5 B5 · 1: Bb3 F4 Bb4 D5 F5 Bb5 · 1-2: A3 E4 A4 C#5 A5
    Map<String,int[]> valves=Map.of("0",new int[]{60,67,72,76,79,84},"2",new int[]{59,66,71,75,78,83},"1",new int[]{58,65,70,74,77,82},"12",new int[]{57,64,69,73,81},
        "13",new int[]{55,62},"23",new int[]{56,63,68,80},"123",new int[]{54,61});
    for(Map.Entry<String,int[]> e:valves.entrySet())for(int written:e.getValue())
      check(e.getKey().equals(InstrumentView.trumpetValves(written-2)),"Trumpet written "+NoteCanvas.noteName(written)+" uses valves "+e.getKey());
    check(InstrumentView.trumpetValves(51)==null && InstrumentView.trumpetValves(83)==null,"Trumpet chart stays within written F#3–C6");
    // Flute basic chart
    var F=InstrumentView.FluteKey.class;
    check(InstrumentView.fluteFingering(65).equals(EnumSet.of(InstrumentView.FluteKey.THUMB,InstrumentView.FluteKey.L1,InstrumentView.FluteKey.L2,InstrumentView.FluteKey.L3,InstrumentView.FluteKey.R1,InstrumentView.FluteKey.E_FLAT)),"Flute F4: thumb, left 1 2 3, right 1, E-flat key");
    check(InstrumentView.fluteFingering(73).equals(EnumSet.of(InstrumentView.FluteKey.E_FLAT)),"Flute C#5: E-flat key only");
    check(!InstrumentView.fluteFingering(62).contains(InstrumentView.FluteKey.E_FLAT) && !InstrumentView.fluteFingering(74).contains(InstrumentView.FluteKey.E_FLAT)
        && !InstrumentView.fluteFingering(74).contains(InstrumentView.FluteKey.L1),"Flute D4 and D5 lift the E-flat key; D5 lifts left 1");
    check(InstrumentView.fluteFingering(76).equals(InstrumentView.fluteFingering(64)) && InstrumentView.fluteFingering(86)==null,"Flute E5 repeats E4; chart ends at C#6");
    // Violin first position
    check(Arrays.equals(InstrumentView.violinPlace(55),new int[]{0,0}) && Arrays.equals(InstrumentView.violinPlace(64),new int[]{1,2})
        && Arrays.equals(InstrumentView.violinPlace(73),new int[]{2,4}) && Arrays.equals(InstrumentView.violinPlace(60),new int[]{0,5})
        && Arrays.equals(InstrumentView.violinPlace(83),new int[]{3,7}) && Arrays.equals(InstrumentView.violinPlace(69),new int[]{2,0}),
        "Violin: G3 open G, E4 D-string 1, C#5 A-string high 2, C4 G-string 3, B5 E-string 4, A4 open A");
    check(InstrumentView.violinPlace(54)==null && InstrumentView.violinPlace(84)==null,"Violin first position covers G3–B5");
    // Harp: C strings red, F strings dark, sharps on the string below with that letter's pedal down
    check(InstrumentView.harpStringColor(60).getRed()>150 && InstrumentView.harpStringColor(65).getBlue()>InstrumentView.harpStringColor(65).getRed()
        && !InstrumentView.harpStringColor(62).equals(InstrumentView.harpStringColor(60)) && !InstrumentView.harpStringColor(62).equals(InstrumentView.harpStringColor(65))
        && InstrumentView.harpStringColor(62).equals(InstrumentView.harpStringColor(67)),"Harp: red C, dark F, one plain colour for the others");
    check(InstrumentView.harpString(61)==60 && InstrumentView.harpPedal(61).equals("C") && InstrumentView.harpPedal(64).isEmpty(),"Harp: C# is the C string with the C pedal down");
    // Contrabass E1 A1 D2 G2
    check(Arrays.equals(InstrumentView.contrabassPlace(28),new int[]{0,0}) && Arrays.equals(InstrumentView.contrabassPlace(33),new int[]{1,0})
        && Arrays.equals(InstrumentView.contrabassPlace(36),new int[]{1,3}) && Arrays.equals(InstrumentView.contrabassPlace(50),new int[]{3,7}),"Contrabass: open E1, open A1, C2 on A string, D3 on G string");
    // Own playing screens: keys follow the piano letters, the mouse plays the instrument itself
    FluteSurface flute=new FluteSurface(x->{},x->{});flute.setSize(1000,420);
    check(flute.pitchForKey('A')==72 && flute.pitchForKey('W')==73 && flute.pitchForKey('K')==84,"Flute keys: A=C5, W=C#5, K=C6");
    java.lang.reflect.Method rail=FluteSurface.class.getDeclaredMethod("rail");rail.setAccessible(true);
    java.awt.Rectangle r=(java.awt.Rectangle)rail.invoke(flute);java.awt.Rectangle pad=flute.railPad(5,r);
    check(flute.pitchAt(new java.awt.Point((int)pad.getCenterX(),(int)pad.getCenterY()))==77,"Flute note rail pad 6 plays F5");
    BowedSurface violin=BowedSurface.violin(x->{},x->{});violin.setSize(1000,420);
    java.lang.reflect.Method rowY=BowedSurface.class.getDeclaredMethod("rowY",int.class),cell=BowedSurface.class.getDeclaredMethod("cellCenter",int.class);
    rowY.setAccessible(true);cell.setAccessible(true);
    // row 1 is the A string (rows from the top: E A D G); two semitones up is B4
    check(violin.pitchAt(new java.awt.Point((int)(double)cell.invoke(violin,2),(int)(double)rowY.invoke(violin,1)))==71,"Violin: A string, 1st finger plays B4");
    check(violin.pitchAt(new java.awt.Point((int)(double)cell.invoke(violin,0),(int)(double)rowY.invoke(violin,3)))==55,"Violin: open G string plays G3");
    BowedSurface bass=BowedSurface.contrabass(x->{},x->{});bass.setSize(1000,420);
    check(bass.pitchAt(new java.awt.Point((int)(double)cell.invoke(bass,0),(int)(double)rowY.invoke(bass,3)))==28,"Contrabass: open E string plays E1");
    HarpSurface harp=new HarpSurface(x->{},x->{});harp.setSize(1000,420);
    java.lang.reflect.Method sx=HarpSurface.class.getDeclaredMethod("stringX",int.class),st=HarpSurface.class.getDeclaredMethod("stringTop",int.class),sb=HarpSurface.class.getDeclaredMethod("stringBottom",int.class);
    sx.setAccessible(true);st.setAccessible(true);sb.setAccessible(true);
    check(harp.pitchAt(new java.awt.Point((int)(double)sx.invoke(harp,7),(int)(((double)st.invoke(harp,7)+(double)sb.invoke(harp,7))/2)))==60,"Harp: the 8th string from the column is middle C");
    check(harp.keyDown('W') && harp.shownPitch()==61 && InstrumentView.harpPedal(61).equals("C"),"Harp: W plays C#4 with the C pedal");
    // Gayageum: sanjo tuning G2 C3 D3 G3 A3 C4 D4 E4 G4 A4 C5 D5 on keys 1..0 - =
    check(java.util.Arrays.equals(GayageumSurface.TUNING,new int[]{43,48,50,55,57,60,62,64,67,69,72,74}),"Gayageum sanjo tuning");
    GayageumSurface gaya=new GayageumSurface(x->{},x->{});gaya.setSize(1000,420);
    check(gaya.keyDown('1')&&gaya.shownPitch()==43&&gaya.keyUp('1')&&gaya.keyDown(java.awt.event.KeyEvent.VK_EQUALS)&&gaya.shownPitch()==74,"Gayageum: 1 plays string 1 (G2), = plays string 12 (D5)");
    java.lang.reflect.Method gy=GayageumSurface.class.getDeclaredMethod("stringY",int.class);gy.setAccessible(true);
    check(gaya.notesAt(new java.awt.Point(500,(int)(double)gy.invoke(gaya,5)))[0]==60,"Gayageum: clicking string 6 plays C4");
    check(MMM.guitarProgram(24) && MMM.guitarProgram(27) && !MMM.guitarProgram(33),"Electric guitar plays on the guitar fretboard");
    MMM.selectInstrument(choices,10);check(MMM.instrumentProgram(choices)==10,"Legacy music-box records preserve their original sound");
    new Settings(50,Model.DRUMS,true);check(phrase(Model.DRUMS,38).instrument()==128,"Percussion persists as a distinct instrument");
    boolean rejected=false;try{phrase(129,38);}catch(IllegalArgumentException expected){rejected=true;}check(rejected,"Invalid instrument remains rejected");
    System.out.println("PASS: "+checks+" instrument identity, MIDI percussion, mixing and legacy checks");
  }
}
