package pe.obracontrol.obracontrol

import android.content.Intent
import io.flutter.embedding.android.FlutterFragmentActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel
import com.quiroz.obras.ui.main.Portal

class MainActivity: FlutterFragmentActivity(){
    private var pending: MethodChannel.Result?=null
    override fun configureFlutterEngine(engine:FlutterEngine){
        super.configureFlutterEngine(engine)
        MethodChannel(engine.dartExecutor.binaryMessenger,"obra").setMethodCallHandler { call, result ->
            val id=call.arguments as? String ?: ""
            if(pending!=null)result.error("busy","Espera un momento",null)
            else if(call.method=="resumen" || call.method=="historial")Portal.leer(this,call.method,id){result.success(it)}
            else {
                pending=result
                Portal.abrir(this,call.method,id)
            }
        }
    }
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){
        if(requestCode==Portal.CODE){
            val result=pending
            pending=null
            result?.success(data?.getStringExtra("datos"))
        }else super.onActivityResult(requestCode,resultCode,data)
    }
}