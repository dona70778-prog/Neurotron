using System;
using System.IO;
using System.Text;
using System.Speech.Recognition;
using System.Speech.Synthesis;
using System.Globalization;
using System.Linq;
using System.Security.Cryptography;
using System.Net.Http;
using System.Windows.Forms;
using Microsoft.Web.WebView2.WinForms;
using System.Web.Script.Serialization;
class MainWindow:Form {
 SpeechSynthesizer speaker;
 Prompt reading;
 void InitSpeaker(){
  if(speaker!=null)return;
  speaker=new SpeechSynthesizer();
  speaker.SpeakStarted+=(s,e)=>{if(e.Prompt==reading)Signal("speech","start");};
  speaker.SpeakProgress+=(s,e)=>{if(e.Prompt==reading)Signal("speech","word");};
  speaker.SpeakCompleted+=(s,e)=>{
   if(e.Prompt!=reading)return;
   reading=null;
   Signal("speech","end");
   if(e.Error!=null)Signal("info","Lettura interrotta. Verifica la voce italiana.");
  };
 }
 void StopSpeaker(){
  reading=null;
  Signal("speech","end");
  if(speaker!=null)speaker.SpeakAsyncCancelAll();
 }
 public class VoicePreferences{public string chosen{get;set;}public int rate{get;set;}public bool read{get;set;}}
 VoicePreferences voicePrefs;
 string VoicePath(){return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"Neurotron","voce.json");}
 void LoadVoicePrefs(){
  if(voicePrefs!=null)return;
  try{voicePrefs=new JavaScriptSerializer().Deserialize<VoicePreferences>(File.ReadAllText(VoicePath()));}catch(Exception){}
  if(voicePrefs==null)voicePrefs=new VoicePreferences();
  if(voicePrefs.chosen==null)voicePrefs.chosen="";
  voicePrefs.rate=Math.Max(-2,Math.Min(2,voicePrefs.rate));
 }
 string[] ItalianNames(){
  return speaker.GetInstalledVoices().Where(x=>x.Enabled&&x.VoiceInfo.Culture.TwoLetterISOLanguageName=="it").OrderByDescending(x=>x.VoiceInfo.Culture.Name=="it-IT").Select(x=>x.VoiceInfo.Name).ToArray();
 }
 void SendVoicePrefs(){
  Signal("voices",new JavaScriptSerializer().Serialize(new{names=ItalianNames(),chosen=voicePrefs.chosen,rate=voicePrefs.rate,read=voicePrefs.read}));
 }
 void SaveVoicePrefs(VoicePreferences next){
  try{
   string path=VoicePath(),temp=path+"."+Guid.NewGuid().ToString("N")+".tmp";
   Directory.CreateDirectory(Path.GetDirectoryName(path));
   File.WriteAllText(temp,new JavaScriptSerializer().Serialize(next),Encoding.UTF8);
   if(File.Exists(path))File.Replace(temp,path,null);else File.Move(temp,path);
   voicePrefs=next;
   speaker.Rate=voicePrefs.rate;
   SendVoicePrefs();
  }catch(Exception){SendVoicePrefs();Signal("info","Impossibile salvare le preferenze vocali.");}
 }
 string seen;
 FileStream LockNotes(string dir){
  for(int n=0;;n++){
   try{return new FileStream(Path.Combine(dir,"memoria.lock"),FileMode.OpenOrCreate,FileAccess.Write,FileShare.None);}
   catch(IOException){if(n==24)throw;System.Threading.Thread.Sleep(20);}
  }
 }
 SpeechRecognitionEngine mic;
 void Signal(string kind,string value){
  if(IsDisposed)return;
  if(InvokeRequired){BeginInvoke(new Action(()=>Signal(kind,value)));return;}
  if(!web.IsDisposed)web.CoreWebView2.PostWebMessageAsString("event:"+kind+":"+value);
 }
 void Voice(string msg){
  try{
   LoadVoicePrefs();
   if(msg=="voices"){
    InitSpeaker();speaker.Rate=voicePrefs.rate;SendVoicePrefs();
    if(voicePrefs.chosen!=""&&!ItalianNames().Contains(voicePrefs.chosen))Signal("info","Voce salvata non disponibile: uso la voce predefinita.");
    return;
   }
   if(msg=="choose"||msg.StartsWith("choose:")){
    InitSpeaker();string chosen=msg=="choose"?"":msg.Substring(7);
    if(chosen!=""&&!ItalianNames().Contains(chosen)){SendVoicePrefs();Signal("info","Voce non disponibile.");return;}
    SaveVoicePrefs(new VoicePreferences{chosen=chosen,rate=voicePrefs.rate,read=voicePrefs.read});return;
   }
   if(msg.StartsWith("rate:")){
    InitSpeaker();int rate=int.Parse(msg.Substring(5));if(rate<-2||rate>2)return;
    SaveVoicePrefs(new VoicePreferences{chosen=voicePrefs.chosen,rate=rate,read=voicePrefs.read});return;
   }
   if(msg=="read:true"||msg=="read:false"){
    InitSpeaker();SaveVoicePrefs(new VoicePreferences{chosen=voicePrefs.chosen,rate=voicePrefs.rate,read=msg=="read:true"});return;
   }
   if(msg=="stop"){StopSpeaker();return;}
   if(msg.StartsWith("speak:")){
    InitSpeaker();
    StopSpeaker();
    var names=ItalianNames();
    if(names.Length==0){Signal("info","Installa una voce italiana nelle impostazioni di Windows.");return;}
    speaker.SelectVoice(names.Contains(voicePrefs.chosen)?voicePrefs.chosen:names[0]);
    speaker.Rate=voicePrefs.rate;
    reading=new Prompt(msg.Substring(6));
    speaker.SpeakAsync(reading);return;
   }
   if(msg=="dict"){
    if(mic==null){
     mic=new SpeechRecognitionEngine(CultureInfo.GetCultureInfo("it-IT"));
     mic.LoadGrammar(new DictationGrammar());
     mic.SetInputToDefaultAudioDevice();
     mic.RecognizeCompleted+=(s,e)=>{if(e.Error==null&&!e.Cancelled&&e.Result!=null)Signal("dict",e.Result.Text);else Signal("info","Dettatura non riuscita.");};
    }
    mic.RecognizeAsync(RecognizeMode.Single);
   }
  }catch(Exception){Signal("info","Verifica il pacchetto vocale italiano e il microfono in Windows.");}
 }
 WebView2 web=new WebView2();
 static HttpClient client=new HttpClient(new HttpClientHandler{AllowAutoRedirect=false}){Timeout=TimeSpan.FromMinutes(6),MaxResponseContentBufferSize=4000000};
 public class Packet{public string url{get;set;}public string key{get;set;}public string body{get;set;}}
 string Archive(string data){
  string dir=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"Neurotron");
  Directory.CreateDirectory(dir);
  string path=Path.Combine(dir,"memoria.dat");
  var scope=DataProtectionScope.CurrentUser;
  using(var guard=LockNotes(dir)){
  var current=File.Exists(path)?Encoding.UTF8.GetString(ProtectedData.Unprotect(File.ReadAllBytes(path),null,scope)):"[]";
  if(data.Length==0)return seen=current;
  if(seen!=current){seen=current;return "stale:"+current;}
  File.WriteAllBytes(path+".tmp",ProtectedData.Protect(Encoding.UTF8.GetBytes(data),null,scope));
  if(File.Exists(path))File.Replace(path+".tmp",path,null);else File.Move(path+".tmp",path);
  return seen=data;
  }
 }
 [STAThread] static void Main(){
  Application.EnableVisualStyles();
  Application.Run(new MainWindow());
 }
 MainWindow(){
  FormClosed+=(s,e)=>{reading=null;if(speaker!=null)speaker.Dispose();if(mic!=null)mic.Dispose();};
  Text="Neurotron";Width=1220;Height=790;
  Icon=System.Drawing.Icon.ExtractAssociatedIcon(Application.ExecutablePath);
  web.CreationProperties=new CoreWebView2CreationProperties{UserDataFolder=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"Neurotron","Profilo")};
  web.Dock=DockStyle.Fill;Controls.Add(web);
  Shown+=async delegate{
   try{
    await web.EnsureCoreWebView2Async(null);
    web.CoreWebView2.Settings.AreDefaultContextMenusEnabled=false;
    web.CoreWebView2.NewWindowRequested+=(s,e)=>e.Handled=true;
    bool initial=true; web.CoreWebView2.NavigationStarting+=(s,e)=>{e.Cancel=!initial;initial=false;};
    web.CoreWebView2.WebMessageReceived+=async(s,e)=>{
     string result="";bool wifi=false,closing=false;
     try{
      string raw=e.TryGetWebMessageAsString();
      if(raw.StartsWith("voice:")){Voice(raw.Substring(6));return;}
      if(raw.StartsWith("mem:")){
       string reply="errore";
       try{reply=Archive(raw.Substring(4));}catch(Exception){}
       web.CoreWebView2.PostWebMessageAsString("mem:"+reply);
       return;
      }
      var p=new JavaScriptSerializer{MaxJsonLength=8000000}.Deserialize<Packet>(raw);
      closing=p.url=="http://127.0.0.1:18761/pilot/end";
      wifi=p.url=="wifi";
      if(wifi){
       string path=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"Neurotron","wifi.dat");
       var json=Encoding.UTF8.GetString(ProtectedData.Unprotect(File.ReadAllBytes(path),null,DataProtectionScope.CurrentUser));
       p.key=new JavaScriptSerializer().Deserialize<System.Collections.Generic.Dictionary<string,string>>(json)["token"];
       p.url="http://127.0.0.1:18761/sync";
      }
      var u=new Uri(p.url);
      if(u.Scheme!="https" && !(u.Scheme=="http" && u.IsLoopback))throw new Exception();
      using(var req=new HttpRequestMessage(HttpMethod.Post,u)){
       if(p.key.Length>0)req.Headers.Add("Authorization","Bearer "+p.key);
       req.Content=new StringContent(p.body,Encoding.UTF8,"application/json");
       using(var res=await client.SendAsync(req)){
        result=res.IsSuccessStatusCode?await res.Content.ReadAsStringAsync():"HTTP "+(int)res.StatusCode;
       }
      }
     }catch(Exception){}
     if(!closing && !web.IsDisposed)web.CoreWebView2.PostWebMessageAsString((wifi?"wifi:":"")+result);
    };
    using(var reader=new StreamReader(typeof(MainWindow).Assembly.GetManifestResourceStream("index.html")))web.NavigateToString(reader.ReadToEnd());
   }catch(Exception){MessageBox.Show("Verifica che Microsoft Edge WebView2 sia installato e che lo ZIP sia stato estratto.","Neurotron");Close();}
  };
 }
}

