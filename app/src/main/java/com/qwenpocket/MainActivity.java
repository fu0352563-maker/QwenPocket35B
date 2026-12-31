package com.qwenpocket;
import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.net.Uri;
import android.widget.*;
public class MainActivity extends Activity {
    private static final int PICK=10;
    private TextView info;
    public void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(1); root.setPadding(24,32,24,24);
        TextView title=new TextView(this); title.setText("QwenPocket 35B"); title.setTextSize(26); root.addView(title);
        info=new TextView(this); info.setText("\n完全离线 · 本地模型实验版\n\n目标设备：荣耀平板 8 / Snapdragon 680 / 8GB RAM\n\n当前版本是安装与模型导入测试壳，尚未集成推理引擎。"); root.addView(info);
        Button choose=new Button(this); choose.setText("选择本地 GGUF 模型"); choose.setOnClickListener(v->{ Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT); i.setType("*/*"); i.addCategory(Intent.CATEGORY_OPENABLE); startActivityForResult(i,PICK); }); root.addView(choose);
        Button check=new Button(this); check.setText("检查本地引擎"); check.setOnClickListener(v->info.setText("引擎状态："+NativeBridge.status()+"\n\n尚不能生成模型回答。")); root.addView(check);
        TextView foot=new TextView(this); foot.setText("\n应用没有 INTERNET 权限，不会连接云端。35B 能否在 8GB RAM 上加载尚未验证。"); root.addView(foot);
        setContentView(root);
    }
    protected void onActivityResult(int r,int c,Intent d) {
        super.onActivityResult(r,c,d);
        if(r==PICK && c==RESULT_OK && d!=null) {
            Uri u=d.getData();
            try { getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch(Exception ignored) {}
            info.setText("已选择模型文件：\n"+u+"\n\n此版本仅完成文件选择，尚未解析或运行 GGUF。");
        }
    }
}
