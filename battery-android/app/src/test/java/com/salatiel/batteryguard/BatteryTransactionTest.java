package com.salatiel.batteryguard;
import org.junit.Test;
import static org.junit.Assert.*;
public class BatteryTransactionTest {
    static class Fake implements BatteryTransaction.Ops {
        BatteryState state=new BatteryState("default",false,false); boolean failWhitelist=false,unverified=false,failOp=false; int changes=0;
        public BatteryState read(){return state;}
        public void setOp(String op)throws Exception{changes++;if(failOp){failOp=false;throw new Exception("Op failed");}state=new BatteryState(op,state.user,state.system);}
        public void setWhitelist(boolean on)throws Exception{changes++;if(failWhitelist){failWhitelist=false;throw new Exception("Whitelist failed");}if(!unverified)state=new BatteryState(state.op,on,state.system);}
    }
    @Test public void changesBothControls(){Fake f=new Fake();assertEquals("OK",BatteryTransaction.apply(f,f.state,f.state.target(0)));assertEquals("allow|1|0",f.state.encode());}
    @Test public void removesExemptionOnRestrict(){Fake f=new Fake();f.state=new BatteryState("allow",true,false);assertEquals("OK",BatteryTransaction.apply(f,f.state,f.state.target(2)));assertEquals("ignore|0|0",f.state.encode());}
    @Test public void restoreExactDefault(){Fake f=new Fake();f.state=new BatteryState("ignore",false,false);assertEquals("OK",BatteryTransaction.apply(f,f.state,new BatteryState("default",true,false)));assertEquals("default|1|0",f.state.encode());}
    @Test public void partialFailureRollsBack(){Fake f=new Fake();f.failWhitelist=true;assertTrue(BatteryTransaction.apply(f,f.state,f.state.target(0)).startsWith("ERROR:"));assertEquals("default|0|0",f.state.encode());}
    @Test public void opFailureRollsBack(){Fake f=new Fake();f.failOp=true;assertTrue(BatteryTransaction.apply(f,f.state,f.state.target(2)).startsWith("ERROR:"));assertEquals("default|0|0",f.state.encode());}
    @Test public void verifyDetectsSilentFailure(){Fake f=new Fake();f.unverified=true;assertTrue(BatteryTransaction.apply(f,f.state,f.state.target(0)).startsWith("ERROR:"));assertEquals("default|0|0",f.state.encode());}
    @Test public void noChangesForImmutableMismatch(){Fake f=new Fake();assertTrue(BatteryTransaction.apply(f,f.state,new BatteryState("allow",false,true)).startsWith("ERROR:"));assertEquals(0,f.changes);}
    @Test public void idempotent(){Fake f=new Fake();assertEquals("OK",BatteryTransaction.apply(f,f.state,f.state));assertEquals(0,f.changes);}
}
