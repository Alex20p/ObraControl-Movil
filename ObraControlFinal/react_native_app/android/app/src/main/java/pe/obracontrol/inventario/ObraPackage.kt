package pe.obracontrol.inventario
import android.app.Activity
import android.content.Intent
import com.facebook.react.ReactPackage
import com.facebook.react.bridge.*
import com.facebook.react.uimanager.ViewManager
import com.quiroz.obras.ui.main.Portal

class ObraPackage : ReactPackage {
    override fun createNativeModules(c:ReactApplicationContext):List<NativeModule> = listOf(ObraModule(c))
    override fun createViewManagers(c:ReactApplicationContext):List<ViewManager<*,*>> = emptyList()
}

class ObraModule(val ctx:ReactApplicationContext): ReactContextBaseJavaModule(ctx) {
    private var pending:Promise?=null
    private val result=object:BaseActivityEventListener(){
        override fun onActivityResult(activity:Activity, requestCode:Int,resultCode:Int,data:Intent?){
            if(requestCode==Portal.CODE){
                val p=pending
                pending=null
                p?.resolve(data?.getStringExtra("datos"))
            }
        }
    }
    init{ctx.addActivityEventListener(result)}
    override fun invalidate(){ctx.removeActivityEventListener(result);super.invalidate()}
    override fun getName()="Obra"
    @ReactMethod fun call(op:String,id:String,promise:Promise){
        ctx.runOnUiQueueThread {
            val host=ctx.currentActivity
            if(host==null || pending!=null){promise.reject("busy","Espera un momento");return@runOnUiQueueThread}
            try{
                if(op=="resumen" || op=="historial")Portal.leer(host,op,id){promise.resolve(it)}
                else{pending=promise;Portal.abrir(host,op,id)}
            }catch(e:Exception){pending=null;promise.reject("open",e)}
        }
    }
}