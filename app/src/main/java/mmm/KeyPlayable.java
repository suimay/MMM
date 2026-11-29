package mmm;

/** An instrument surface that can be played from the computer keyboard without holding focus. */
public interface KeyPlayable {
  /** True when this key code plays something on the surface. */
  boolean playsKey(int code);
  /** Starts the sound for a key; returns true when the key belongs to this surface. */
  boolean keyDown(int code);
  /** Ends the sound for a held key; returns true when the key was held here. */
  boolean keyUp(int code);
  void releaseAll();
}
