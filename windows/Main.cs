using System;
using System.IO;
using System.Text;
using System.Security.Cryptography;
using System.Net.Http;
using System.Windows.Forms;
using Microsoft.Web.WebView2.WinForms;
using System.Web.Script.Serialization;
class MainWindow:Form {
 WebView2 web=new WebView2();
 static HttpClient client=new HttpClient(new HttpClientHandler{AllowAutoRedirect=false}){MaxResponseContentBufferSize=4000000};
 public class Packet{public string url{get;set;}public string key{get;set;}public string body{get;set;}}
 static string Archive(string data){
  string dir=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"Neurotron");
  Directory.CreateDirectory(dir);
  string path=Path.Combine(dir,"memoria.dat");
  var scope=DataProtectionScope.CurrentUser;
  if(data.Length==0)return File.Exists(path)?Encoding.UTF8.GetString(ProtectedData.Unprotect(File.ReadAllBytes(path),null,scope)):"[]";
  File.WriteAllBytes(path+".tmp",ProtectedData.Protect(Encoding.UTF8.GetBytes(data),null,scope));
  if(File.Exists(path))File.Replace(path+".tmp",path,null);else File.Move(path+".tmp",path);
  return data;
 }
 [STAThread] static void Main(){
  Application.EnableVisualStyles();
  Application.Run(new MainWindow());
 }
 MainWindow(){
  Text="Neurotron";Width=820;Height=740;
  web.CreationProperties=new CoreWebView2CreationProperties{UserDataFolder=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"Neurotron","Profilo")};
  web.Dock=DockStyle.Fill;Controls.Add(web);
  Shown+=async delegate{
   try{
    await web.EnsureCoreWebView2Async(null);
    web.CoreWebView2.Settings.AreDefaultContextMenusEnabled=false;
    web.CoreWebView2.NewWindowRequested+=(s,e)=>e.Handled=true;
    bool initial=true; web.CoreWebView2.NavigationStarting+=(s,e)=>{e.Cancel=!initial;initial=false;};
    web.CoreWebView2.WebMessageReceived+=async(s,e)=>{
     string result="";
     try{
      string raw=e.TryGetWebMessageAsString();
      if(raw.StartsWith("mem:")){
       string reply="errore";
       try{reply=Archive(raw.Substring(4));}catch(Exception){}
       web.CoreWebView2.PostWebMessageAsString("mem:"+reply);
       return;
      }
      var p=new JavaScriptSerializer().Deserialize<Packet>(raw);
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
     if(!web.IsDisposed)web.CoreWebView2.PostWebMessageAsString(result);
    };
    using(var reader=new StreamReader(typeof(MainWindow).Assembly.GetManifestResourceStream("index.html")))web.NavigateToString(reader.ReadToEnd());
   }catch(Exception){MessageBox.Show("Verifica che Microsoft Edge WebView2 sia installato e che lo ZIP sia stato estratto.","Neurotron");Close();}
  };
 }
}

