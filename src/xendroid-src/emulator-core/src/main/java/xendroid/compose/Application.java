package xendroid.compose;

import android.content.Context;
import android.util.Log;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;

import xendroid.hardware.ProcessorInfo;

// Created by xendroid on 2025/7/31.
// SPDX-License-Identifier: WTFPL
public class Application extends android.app.Application{
    private static final String TAG = "XendroidApplication";

    static File get_app_data_dir(){
        File external = ctx.getExternalFilesDir("compose");
        return external != null ? external : get_internal_data_dir();
    }
    public static File get_internal_data_dir()
    {
        return new File(ctx.getApplicationInfo().dataDir,"compose");
    }
    //sdcardfs文件系统无法创建可执行文件，只能放在内部存储(ext4)
    public static File get_custom_driver_dir()
    {
        return new File(get_internal_data_dir(),"driver");
    }
    public static File get_default_config_file(){
        return new File(Application.get_app_data_dir(),"default_config.toml");
    }

    public static File get_global_config_file(){
        return new File(Application.get_app_data_dir(),"xenia-canary.config.toml");
    }

    public  static byte[] load_assets_file(Context ctx,String asset_file_path) {
        try {
            InputStream in = ctx.getAssets().open(asset_file_path);
            int size = in.available();
            byte[] buffer = new byte[size];
            in.read(buffer);
            in.close();
            return buffer;
        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }
    }
    static String load_default_config_str(Context ctx){
        byte[] data = Application.load_assets_file(ctx,"config/default_config.toml");
        return data == null ? null : new String(data, java.nio.charset.StandardCharsets.UTF_8);
    }

    public static File get_uri_info_list_file(){
        return new File(Application.get_app_data_dir(),"uri_info_list.json");
    }

    public static File get_virtual_control_config_file(){
        return new File(Application.get_app_data_dir(),"virtual_control_config.json");
    }
    private static volatile boolean gpu_probe_complete = false;

    // Probe Vulkan on demand. Application is also instantiated in the separate :emu
    // process, so probing here made ordinary launcher startup depend on vendor drivers.
    public static String get_gpu_device_name_vk() {
        if (!gpu_probe_complete) {
            synchronized (Application.class) {
                if (!gpu_probe_complete) {
                    try {
                        String detected = ProcessorInfo.gpu_get_physical_device_name_vk();
                        gpu_device_name_vk = detected == null || detected.trim().isEmpty()
                                ? null : detected;
                        Log.i(TAG, "Vulkan GPU probe: " +
                                (gpu_device_name_vk == null ? "unavailable" : gpu_device_name_vk));
                    } catch (Throwable error) {
                        gpu_device_name_vk = null;
                        Log.e(TAG, "Vulkan GPU probe failed; frontend remains available", error);
                    } finally {
                        gpu_probe_complete = true;
                    }
                }
            }
        }
        return gpu_device_name_vk;
    }

    static boolean device_support_vulkan() {
        return get_gpu_device_name_vk() != null;
    }

    static boolean should_delay_load() {
        String gpu = get_gpu_device_name_vk();
        // Unknown GPU state is never treated as permission to eagerly load libe.so.
        return gpu == null
                || gpu.contains("Adreno (TM) 5")
                || gpu.contains("Adreno (TM) 6");
    }

    public  static Context ctx;
    public static volatile String gpu_device_name_vk;
    @Override
    public void onCreate()
    {
        super.onCreate();

        Application.ctx=this;
        // Vulkan probing is lazy. The launcher remains usable without a working
        // Vulkan driver; capability is checked only when a GPU-backed feature is requested.

        String[] entry={"cache","cache0","cache1",};
        for(String e:entry){
            File f=new File(get_app_data_dir(),e);
            f.mkdirs();
        }
        // Refresh, not just create: it is a cache of the bundled asset, and the
        // settings UI diffs against it to decide what is modified from default.
        File default_config_file=get_default_config_file();
        String bundled_config = load_default_config_str(this);
        if (bundled_config != null && (!default_config_file.exists()
                || !bundled_config.equals(Utils.load_string(default_config_file)))) {
            Utils.save_string(default_config_file, bundled_config);
        } else if (bundled_config == null) {
            Log.e(TAG, "Bundled default_config.toml is missing; preserving existing config");
        }

        // Never load libe.so from Application.onCreate(). The native engine is
        // initialized on a background thread only when the user requests a native feature.

    }

}
