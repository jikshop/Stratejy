package ir.azmoonyar.daftarchestrategy;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(RahbordNativePlugin.class);
        super.onCreate(savedInstanceState);
    }
}
