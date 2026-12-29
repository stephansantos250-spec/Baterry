package com.salatiel.batteryguard;
import org.junit.Test;
import static org.junit.Assert.*;
public class ModeParserTest {
    @Test public void ignoredMode(){assertEquals("ignore",ModeParser.parse("RUN_ANY_IN_BACKGROUND: ignore; time=+3m"));}
    @Test public void allowedMode(){assertEquals("allow",ModeParser.parse("RUN_ANY_IN_BACKGROUND: allow"));}
    @Test public void defaultMode(){assertEquals("default",ModeParser.parse("RUN_ANY_IN_BACKGROUND: default"));}
    @Test public void noOperations(){assertEquals("default",ModeParser.parse("No operations."));}
    @Test public void uidMode(){assertEquals("ignore",ModeParser.parse("Uid mode: RUN_ANY_IN_BACKGROUND: ignore"));}
    @Test public void foregroundMode(){assertEquals("foreground",ModeParser.parse("RUN_ANY_IN_BACKGROUND: foreground"));}
    @Test public void deniedMode(){assertEquals("deny",ModeParser.parse("RUN_ANY_IN_BACKGROUND: deny"));}
    @Test public void unknownIsNotAllowed(){assertTrue(ModeParser.parse("Permission denied").startsWith("ERROR:"));}
    @Test public void nullIsNotAllowed(){assertTrue(ModeParser.parse(null).startsWith("ERROR:"));}
    @Test public void unknownModeIsError(){assertTrue(ModeParser.parse("RUN_ANY_IN_BACKGROUND: other").startsWith("ERROR:"));}
}
