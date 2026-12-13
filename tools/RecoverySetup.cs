// Local owner-operated recovery UI. No password values are written to disk or command arguments.
using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Security.AccessControl;
using System.Security.Cryptography;
using System.Security.Principal;
using System.Text;
using System.Threading.Tasks;
using System.Web.Script.Serialization;
using System.Windows.Forms;

internal static class RecoverySetup {
    private static readonly JavaScriptSerializer Json = new JavaScriptSerializer();
    private static byte[] Hex(string text) {
        if(text.Length % 2 != 0) throw new InvalidDataException();
        byte[] data = new byte[text.Length / 2];
        for(int i=0;i<data.Length;i++) data[i]=Convert.ToByte(text.Substring(i*2,2),16);
        return data;
    }
    private static string Unprotect(string encoded) {
        byte[] bytes=ProtectedData.Unprotect(Hex(encoded),null,DataProtectionScope.CurrentUser);
        try { return Encoding.Unicode.GetString(bytes); } finally { Array.Clear(bytes,0,bytes.Length); }
    }
    [STAThread] private static int Main(string[] args) {
        try {
            if(args.Length==2 && args[0]=="--self-test")
                return Unprotect(File.ReadAllText(args[1]).Trim())=="Synthetic recovery setup check" ? 0 : 2;
            Dictionary<string,object> config=Json.Deserialize<Dictionary<string,object>>(File.ReadAllText(Path.Combine(AppDomain.CurrentDomain.BaseDirectory,"launcher-config.json")));
            Application.EnableVisualStyles();Application.SetCompatibleTextRenderingDefault(false);
            Application.Run(new RecoveryForm((string)config["workspace"],(string)config["python"],(string)config["sdk"],config.ContainsKey("resume_directory")?(string)config["resume_directory"]:null));
            return 0;
        } catch { MessageBox.Show("Recovery setup could not start. The original installation and signing key are unchanged.","Garmentiva Recovery Setup");return 1; }
    }
    private sealed class RecoveryForm : Form {
        private readonly string workspace,python,sdk,output;
        private readonly TextBox first=new TextBox(),second=new TextBox();
        private readonly Button action=new Button();
        private readonly Label status=new Label();
        private string phase="protect";
        private Process child;
        internal RecoveryForm(string repo,string pythonPath,string sdkPath,string resume) {
            workspace=repo;python=pythonPath;sdk=sdkPath;
            if(!File.Exists(Path.Combine(workspace,"scripts","protect_recovery.py")) || !File.Exists(python)) throw new InvalidDataException();
            output=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.UserProfile),".codex","garmentiva-recovery",DateTime.UtcNow.ToString("yyyyMMdd-HHmmss")+"-"+Guid.NewGuid().ToString("N").Substring(0,8));
            if(!String.IsNullOrEmpty(resume)) {
                string allowed=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.UserProfile),".codex","garmentiva-recovery")+Path.DirectorySeparatorChar;
                string requested=Path.GetFullPath(resume);
                if(!requested.StartsWith(allowed,StringComparison.OrdinalIgnoreCase) || !Directory.Exists(requested)) throw new InvalidDataException();
                foreach(string file in new string[]{"signing.garmvault","records.garmvault","rollback.garmvault","recovery-report.private.json"})
                    if(!File.Exists(Path.Combine(requested,file))) throw new InvalidDataException();
                output=requested;phase="verify";
            }
            DirectoryInfo directory=Directory.CreateDirectory(output);
            SecurityIdentifier owner=WindowsIdentity.GetCurrent().User;
            DirectorySecurity acl=new DirectorySecurity();acl.SetOwner(owner);acl.SetAccessRuleProtection(true,false);
            foreach(SecurityIdentifier sid in new SecurityIdentifier[] {owner,new SecurityIdentifier("S-1-5-18")})
                acl.AddAccessRule(new FileSystemAccessRule(sid,FileSystemRights.FullControl,InheritanceFlags.ContainerInherit|InheritanceFlags.ObjectInherit,PropagationFlags.None,AccessControlType.Allow));
            directory.SetAccessControl(acl);
            Text="Garmentiva Recovery Setup";ClientSize=new Size(660,570);StartPosition=FormStartPosition.CenterScreen;
            FormBorderStyle=FormBorderStyle.FixedDialog;MaximizeBox=false;Font=new Font("Segoe UI",10);
            Label intro=new Label();intro.SetBounds(24,18,612,145);
            intro.Text="Create encrypted local copies of the existing signing key, records/photos and original Fire installation. No uninstall, data clear, purchase or paid service.\r\n\r\nThe original Fire app will be stopped for a consistent snapshot. Reopen it afterwards. Restoration is rehearsed in a separate QA database. Keep the device connected.";
            Label firstLabel=new Label();firstLabel.SetBounds(24,170,612,25);firstLabel.Text="Recovery phrase (20-128 characters; not your Amazon password)";
            first.SetBounds(24,199,612,30);first.UseSystemPasswordChar=true;first.MaxLength=128;
            Label secondLabel=new Label();secondLabel.SetBounds(24,243,612,25);secondLabel.Text="Repeat recovery phrase";
            second.SetBounds(24,272,612,30);second.UseSystemPasswordChar=true;second.MaxLength=128;
            Label warning=new Label();warning.SetBounds(24,314,612,50);warning.Text="Keep the phrase in your own secure offline record. It cannot be recovered. Do not send it in chat. Re-enter it after creation to test saved-file recovery.";
            action.SetBounds(24,373,430,40);action.Text="Create and validate protected copies";action.Click+=OnAction;
            status.SetBounds(24,425,612,125);status.Text="Ready. Original installation and signing identity are retained.";
            if(phase=="verify") {action.Text="Verify saved copies with a fresh phrase entry";status.Text="Existing encrypted copies retained. Enter the SAME recovery phrase in both fields to verify them with the current restore checks. No new phrase or replacement is needed.";}
            Controls.AddRange(new Control[] {intro,firstLabel,first,secondLabel,second,warning,action,status});
            FormClosing+=delegate { first.Clear();second.Clear();if(child!=null && !child.HasExited) child.Kill(); };
        }
        private static string Quote(string arg) { if(arg.Contains("\"")) throw new InvalidDataException();return "\""+arg+"\""; }
        private async void OnAction(object sender,EventArgs eventArgs) {
            if(phase=="done") { Close();return; }
            if(first.Text.Length<20 || first.Text.Length>128 || first.Text!=second.Text) {status.Text="Enter matching 20-128 character phrases in both fields.";return;}
            action.Enabled=false;first.Enabled=false;second.Enabled=false;status.Text="Working locally. Keep the Fire connected. No personal installation is being replaced.";
            try {
                Dictionary<string,object> request=new Dictionary<string,object>();request["recoveryPhrase"]=first.Text;
                if(phase=="protect") {
                    string path=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.UserProfile),".codex","signing","garmentiva-candidate","signing.local.json");
                    Dictionary<string,object> signing=Json.Deserialize<Dictionary<string,object>>(File.ReadAllText(path));
                    if((string)signing["state"]!="ready" || (string)signing["applicationId"]!="com.garmentiva.app" || (string)signing["purpose"]!="LOCAL_CANDIDATE_NOT_REGISTERED_WITH_ANY_STORE") throw new InvalidDataException();
                    request["keyPath"]=signing["keystorePath"];request["alias"]=signing["alias"];request["storePassword"]=Unprotect((string)signing["passwordDpapi"]);
                }
                ProcessStartInfo start=new ProcessStartInfo(python);
                start.Arguments=Quote(Path.Combine(workspace,"scripts","protect_recovery.py"))+" --output "+Quote(output)+" --sdk "+Quote(sdk)+" --action "+phase;
                start.WorkingDirectory=workspace;start.UseShellExecute=false;start.CreateNoWindow=true;start.RedirectStandardInput=true;start.RedirectStandardOutput=true;start.RedirectStandardError=true;start.StandardOutputEncoding=Encoding.UTF8;
                child=new Process();child.StartInfo=start;child.Start();
                // Consume the single framed result rather than waiting for EOF
                // from pipe handles that adb descendants may keep open.
                Task<string> stdout=child.StandardOutput.ReadLineAsync();Task<string> stderr=child.StandardError.ReadToEndAsync();
                Task ignoredErrors=stderr.ContinueWith(t=>{var ignored=t.Exception;},TaskContinuationOptions.OnlyOnFaulted);
                byte[] bytes=Encoding.UTF8.GetBytes(Json.Serialize(request));request.Clear();first.Clear();second.Clear();
                child.StandardInput.BaseStream.Write(bytes,0,bytes.Length);child.StandardInput.BaseStream.Flush();child.StandardInput.Close();Array.Clear(bytes,0,bytes.Length);
                await Task.Run((Action)delegate {while(!child.WaitForExit(250)) {} });
                if(await Task.WhenAny(stdout,Task.Delay(3000))!=stdout)throw new InvalidDataException();
                string response=await stdout;
                Dictionary<string,object> result=Json.Deserialize<Dictionary<string,object>>(response);
                status.Text=(string)result["message"]+"\r\nProtected folder: "+output;
                if(child.ExitCode!=0 || !(bool)result["ok"]) return;
                if(phase=="protect") {phase="verify";action.Text="Verify saved copies with a fresh phrase entry";}
                else {phase="done";action.Text="Recovery verified - close window";}
            } catch {status.Text="Local recovery did not complete. Original app retained. Reopen it if stopped. Protected partial results are retained; no replacement is authorized.";}
            finally {first.Enabled=true;second.Enabled=true;action.Enabled=true;if(child!=null){child.Dispose();child=null;}}
        }
    }
}
