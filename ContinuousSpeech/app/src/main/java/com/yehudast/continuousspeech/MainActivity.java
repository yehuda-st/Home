package com.yehudast.continuousspeech;
import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.media.*;
import android.os.*;
import android.speech.*;
import android.widget.*;
import java.io.*;
import java.util.ArrayList;

public class MainActivity extends Activity {
 static final String PREFIX="com.yehudast.continuousspeech.";
 TextView status, output; CheckBox local;
 SpeechRecognizer recognizer; AudioRecord recorder;
 ParcelFileDescriptor readEnd, writeEnd;
 volatile boolean recording; boolean active, stopping;
 int generation; final StringBuilder transcript=new StringBuilder();
 final Handler handler=new Handler(Looper.getMainLooper());
 @Override public void onCreate(Bundle b){super.onCreate(b);
 LinearLayout layout=new LinearLayout(this); layout.setOrientation(1); layout.setPadding(24,48,24,24);
 status=new TextView(this); output=new TextView(this); local=new CheckBox(this); local.setText("On-device only"); local.setChecked(true);
 layout.addView(status); layout.addView(local);
 for(String label:new String[]{"Start","Stop","Cancel","Copy"}){Button button=new Button(this);button.setText(label);layout.addView(button);button.setOnClickListener(v->{switch(label){case "Start":start();break;case "Stop":stop();break;case "Cancel":finishSession("Cancelled",false);break;case "Copy":copy();break;}});}
 ScrollView scroll=new ScrollView(this);scroll.addView(output);layout.addView(scroll);setContentView(layout);status.setText("Ready");handle(getIntent());}
 @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);handle(i);}
 void handle(Intent i){String a=i.getAction();if((PREFIX+"START").equals(a)){if(i.hasExtra("on_device"))local.setChecked(i.getBooleanExtra("on_device",true));start();}else if((PREFIX+"STOP").equals(a))stop();else if((PREFIX+"CANCEL").equals(a))finishSession("Cancelled",false);}
 void start(){if(active)return;if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},1);return;}
 if(local.isChecked()&&!SpeechRecognizer.isOnDeviceRecognitionAvailable(this)){status.setText("On-device recognition unavailable");return;}
 transcript.setLength(0);output.setText("");active=true;stopping=false;final int token=++generation;
 try{recognizer=local.isChecked()?SpeechRecognizer.createOnDeviceSpeechRecognizer(this):SpeechRecognizer.createSpeechRecognizer(this);
 recognizer.setRecognitionListener(new RecognitionListener(){
 boolean segmented=false;
 boolean valid(){return active&&generation==token;}
 public void onReadyForSpeech(Bundle b){if(valid())status.setText("Listening");}
 public void onBeginningOfSpeech(){} public void onRmsChanged(float f){} public void onBufferReceived(byte[] b){}
 public void onEndOfSpeech(){if(valid()&&!stopping)status.setText("Engine detected end of speech; awaiting result");}
 public void onError(int e){if(valid())finishSession("Recognition error "+e,false);}
 public void onResults(Bundle b){if(!valid())return;if(!segmented)append(b);finishSession(stopping?"Finished":"Engine ended early",true);}
 public void onPartialResults(Bundle b){if(valid()){ArrayList<String> a=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);if(a!=null&&!a.isEmpty())output.setText(transcript.toString()+" "+a.get(0));}}
 public void onEvent(int e,Bundle b){}
 public void onSegmentResults(Bundle b){if(valid()){segmented=true;append(b);}}
 public void onEndOfSegmentedSession(){if(valid())finishSession(stopping?"Finished":"Engine ended early",true);}
 });
 ParcelFileDescriptor[] pipe=ParcelFileDescriptor.createPipe();readEnd=pipe[0];writeEnd=pipe[1];
 int size=AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
 if(size<=0)throw new IOException("Unsupported audio format");
 recorder=new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(size,4096));
 if(recorder.getState()!=AudioRecord.STATE_INITIALIZED)throw new IOException("AudioRecord initialization failed");
 Intent intent=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
 intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
 intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"he-IL");
 intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true);
 intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE,readEnd);
 intent.putExtra(RecognizerIntent.EXTRA_SEGMENTED_SESSION,RecognizerIntent.EXTRA_AUDIO_SOURCE);
 intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE,16000);
 intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT,1);
 intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING,AudioFormat.ENCODING_PCM_16BIT);
 recognizer.startListening(intent);recorder.startRecording();recording=true;
 final AudioRecord source=recorder;final ParcelFileDescriptor sink=writeEnd;
 new Thread(()->{try(OutputStream stream=new ParcelFileDescriptor.AutoCloseOutputStream(sink)){byte[] buffer=new byte[3200];while(recording&&generation==token){int n=source.read(buffer,0,buffer.length);if(n>0)stream.write(buffer,0,n);else if(n<0)break;}}catch(Exception e){handler.post(()->{if(active&&generation==token&&!stopping)finishSession("Audio pipe failed",false);});}finally{handler.post(()->{if(active&&generation==token&&!stopping)finishSession("Audio stream ended early",false);});}},"AudioPipe").start();
 status.setText("Starting recognizer");
 }catch(Exception e){finishSession("Start failed: "+e.getMessage(),false);}}
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==1&&g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)start();}
 void append(Bundle b){ArrayList<String> a=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);if(a!=null&&!a.isEmpty()){if(transcript.length()>0)transcript.append(' ');transcript.append(a.get(0));output.setText(transcript.toString());}}
 void stop(){if(!active||stopping)return;stopping=true;recording=false;status.setText("Waiting for final result");if(recorder!=null)try{recorder.stop();}catch(Exception ignored){} final int token=generation;handler.postDelayed(()->{if(active&&generation==token)finishSession("Final result timeout",false);},15000);}
 void copy(){((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Speech",transcript.toString()));}
 void finishSession(String message,boolean success){active=false;recording=false;generation++;if(recorder!=null){try{recorder.stop();}catch(Exception ignored){}recorder.release();recorder=null;}if(recognizer!=null){recognizer.destroy();recognizer=null;}try{if(readEnd!=null)readEnd.close();}catch(Exception ignored){}try{if(writeEnd!=null)writeEnd.close();}catch(Exception ignored){}readEnd=null;writeEnd=null;status.setText(message);output.setText(transcript.toString());if(success)copy();}
 @Override protected void onDestroy(){finishSession("Closed",false);super.onDestroy();}
}
