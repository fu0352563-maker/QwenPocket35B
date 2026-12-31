package com.qwenpocket;
import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.net.Uri;
import android.database.Cursor;
import android.provider.OpenableColumns;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int PICK=10;
    private TextView status, chat;
    private EditText input;
    private Button load, send;
    private File modelFile;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();

    public void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(20,24,20,16);
        TextView title=new TextView(this); title.setText("QwenPocket 35B"); title.setTextSize(25); root.addView(title);
        status=new TextView(this); status.setText("离线引擎：llama.cpp CPU · 尚未加载模型"); status.setPadding(0,12,0,12); root.addView(status);
        Button choose=new Button(this); choose.setText("① 选择本地 GGUF 模型"); choose.setOnClickListener(v->{
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT); i.setType("*/*"); i.addCategory(Intent.CATEGORY_OPENABLE); startActivityForResult(i,PICK);
        }); root.addView(choose);
        load=new Button(this); load.setText("② 加载模型"); load.setEnabled(false); load.setOnClickListener(v->loadModel()); root.addView(load);
        ScrollView scroll=new ScrollView(this);
        chat=new TextView(this); chat.setText("本地对话区\n\n选择 GGUF 文件并成功加载后即可尝试生成。\n"); chat.setTextSize(16); chat.setPadding(4,12,4,12); scroll.addView(chat,new ScrollView.LayoutParams(-1,-2));
        LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,0,1); sp.topMargin=12; root.addView(scroll,sp);
        input=new EditText(this); input.setHint("输入消息…"); root.addView(input);
        send=new Button(this); send.setText("发送（最多 128 tokens）"); send.setEnabled(false); send.setOnClickListener(v->generate()); root.addView(send);
        TextView note=new TextView(this); note.setText("完全离线：无 INTERNET 权限。CPU 模式；35B 在 8GB RAM 上可能无法加载。"); note.setTextSize(12); note.setPadding(0,8,0,0); root.addView(note);
        setContentView(root);
        status.setText("引擎状态："+NativeBridge.status());
    }
    private String displayName(Uri uri) {
        try(Cursor c=getContentResolver().query(uri,null,null,null,null)) {
            if(c!=null && c.moveToFirst()){ int i=c.getColumnIndex(OpenableColumns.DISPLAY_NAME); if(i>=0)return c.getString(i); }
        } catch(Exception ignored) {}
        return "model.gguf";
    }
    protected void onActivityResult(int r,int c,Intent d) {
        super.onActivityResult(r,c,d);
        if(r==PICK && c==RESULT_OK && d!=null && d.getData()!=null) {
            Uri uri=d.getData();
            status.setText("正在将模型复制到应用私有存储…");
            worker.execute(()->{
                File target=new File(getFilesDir(), "model.gguf");
                try(InputStream in=getContentResolver().openInputStream(uri); OutputStream out=new FileOutputStream(target)) {
                    if(in==null) throw new IOException("无法打开文件");
                    byte[] buf=new byte[1024*1024]; int n; long total=0;
                    while((n=in.read(buf))!=-1){ out.write(buf,0,n); total+=n; }
                    out.flush();
                    final long totalBytes = total;
                    final String pickedName = displayName(uri);
                    runOnUiThread(()->{ modelFile=target; status.setText("已导入："+pickedName+"（"+(totalBytes/1024/1024)+" MB）。点击加载。"); load.setEnabled(true); });
                } catch(Exception e) { runOnUiThread(()->status.setText("导入失败："+e.getMessage())); }
            });
        }
    }
    private void loadModel() {
        if(modelFile==null)return;
        load.setEnabled(false); status.setText("正在加载模型。35B 可能耗时很久或因内存不足失败…");
        worker.execute(()->{
            String result;
            try { result=NativeBridge.loadModel(modelFile.getAbsolutePath()); }
            catch(OutOfMemoryError e){ result="加载失败：Android 系统内存不足。"; }
            catch(Throwable e){ result="原生引擎错误："+e.getMessage(); }
            final String msg=result;
            runOnUiThread(()->{ status.setText(msg); send.setEnabled(msg.contains("推理就绪")); load.setEnabled(true); });
        });
    }
    private void generate() {
        String q=input.getText().toString().trim(); if(q.isEmpty())return;
        input.setText(""); send.setEnabled(false);
        chat.append("\n你： "+q+"\nQwen：思考中…\n");
        worker.execute(()->{
            String result;
            try { result=NativeBridge.generate("<|im_start|>user\n"+q+"<|im_end|>\n<|im_start|>assistant\n",128); }
            catch(Throwable e){ result="推理异常："+e.getMessage(); }
            final String answer=result;
            runOnUiThread(()->{ chat.append(answer+"\n"); send.setEnabled(true); });
        });
    }
    protected void onDestroy(){ super.onDestroy(); worker.shutdown(); }
}
