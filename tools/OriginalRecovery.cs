// Local owner-operated rollback window. The phrase is sent only through stdin.
using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Text;
using System.Threading.Tasks;
using System.Web.Script.Serialization;
using System.Windows.Forms;

internal static class OriginalRecovery {
    [STAThread] private static void Main() {
        Application.EnableVisualStyles();Application.SetCompatibleTextRenderingDefault(false);
        try { Application.Run(new RecoveryForm()); }
        catch { MessageBox.Show("The original recovery window could not start. Keep your protected recovery copies.","Garmentiva Original Recovery"); }
    }
    private sealed class RecoveryForm:Form {
        private readonly TextBox phrase=new TextBox(),repeat=new TextBox();
        private readonly Button action=new Button();
        private readonly Label status=new Label();
        private readonly JavaScriptSerializer json=new JavaScriptSerializer();
        private readonly Dictionary<string,object> config;
        private Process child;
        internal RecoveryForm() {
            config=json.Deserialize<Dictionary<string,object>>(File.ReadAllText(Path.Combine(AppDomain.CurrentDomain.BaseDirectory,"original-recovery-config.json")));
            Text="Garmentiva Original Recovery";ClientSize=new Size(680,495);StartPosition=FormStartPosition.CenterScreen;
            FormBorderStyle=FormBorderStyle.FixedDialog;MaximizeBox=false;Font=new Font("Segoe UI",10);
            Label intro=new Label();intro.SetBounds(24,18,632,127);
            bool absent=config.ContainsKey("allow_absent_original") && (bool)config["allow_absent_original"];
            intro.Text=absent ? "Approved fallback only: if Garmentiva is absent from all profiles, reinstall the verified original APK, reinstate the verified-empty secondary installation and restore owner records/photos. Any installed or retained target blocks this path.\r\n\r\nNo uninstall, account change, purchase or paid service. Existing owner records will never be overwritten." : "The LAT replacement was blocked because another Fire profile retains the original package. Restore the original offline app and its verified records/photos into owner profile 0 only.\r\n\r\nNo other profile is read or changed. No uninstall, account change, purchase or paid service. Existing owner records will never be overwritten.";
            Label label=new Label();label.SetBounds(24,152,632,25);label.Text="Enter your EXISTING recovery phrase (do not send it in chat)";
            phrase.SetBounds(24,184,632,30);phrase.UseSystemPasswordChar=true;phrase.MaxLength=128;
            Label label2=new Label();label2.SetBounds(24,226,632,25);label2.Text="Repeat the same recovery phrase";
            repeat.SetBounds(24,257,632,30);repeat.UseSystemPasswordChar=true;repeat.MaxLength=128;
            action.SetBounds(24,310,500,40);action.Text="Restore and verify original owner profile";action.Click+=Restore;
            status.SetBounds(24,370,632,100);status.Text=absent ? "Keep the Fire connected. Saved encrypted vaults remain intact. Only an absent target with the specific recorded fallback approval may be reinstalled. Existing owner records are never overwritten." : "Keep the Fire connected. Saved encrypted vaults remain intact. The conflicting store update cannot replace the retained original signer. Open the original app afterwards to review data and resume reminders.";
            Controls.AddRange(new Control[]{intro,label,phrase,label2,repeat,action,status});
            FormClosing+=delegate(object sender,FormClosingEventArgs e) { if(child!=null && !child.HasExited) {e.Cancel=true;return;} phrase.Clear();repeat.Clear(); };
        }
        private static string Quote(string value) { if(value.Contains("\""))throw new InvalidDataException();return "\""+value+"\""; }
        private async void Restore(object sender,EventArgs args) {
            if(phrase.Text.Length<20 || phrase.Text!=repeat.Text) {status.Text="Enter your same existing 20-128 character phrase in both fields.";return;}
            action.Enabled=false;phrase.Enabled=false;repeat.Enabled=false;status.Text="Checking the verified recovery and restoring only the original owner profile. Keep the Fire connected.";
            try {
                var request=new Dictionary<string,object>();request["recoveryPhrase"]=phrase.Text;
                var start=new ProcessStartInfo((string)config["python"]);
                start.Arguments=Quote(Path.Combine((string)config["workspace"],"scripts","restore_original_fire.py"))+" --recovery-directory "+Quote((string)config["recovery_directory"]);
                if(config.ContainsKey("allow_absent_original") && (bool)config["allow_absent_original"])start.Arguments+=" --allow-absent-original";
                start.WorkingDirectory=(string)config["workspace"];start.UseShellExecute=false;start.CreateNoWindow=true;start.RedirectStandardInput=true;start.RedirectStandardOutput=true;start.RedirectStandardError=true;start.StandardOutputEncoding=Encoding.UTF8;
                child=new Process();child.StartInfo=start;child.Start();
                // The backend emits exactly one JSON line. Descendant adb
                // processes may retain inherited pipe handles after it exits;
                // do not wait for pipe EOF to recognize that completed result.
                Task<string> stdout=child.StandardOutput.ReadLineAsync(),stderr=child.StandardError.ReadToEndAsync();
                Task ignoredErrors=stderr.ContinueWith(t=>{var ignored=t.Exception;},TaskContinuationOptions.OnlyOnFaulted);
                byte[] bytes=Encoding.UTF8.GetBytes(json.Serialize(request));request.Clear();phrase.Clear();repeat.Clear();
                child.StandardInput.BaseStream.Write(bytes,0,bytes.Length);child.StandardInput.BaseStream.Flush();child.StandardInput.Close();Array.Clear(bytes,0,bytes.Length);
                await Task.Run((Action)delegate {while(!child.WaitForExit(250)) {} });
                if(await Task.WhenAny(stdout,Task.Delay(3000))!=stdout)throw new InvalidDataException();
                string response=await stdout;
                var result=json.Deserialize<Dictionary<string,object>>(response);status.Text=(string)result["message"];
                if(child.ExitCode==0 && (bool)result["ok"]) {action.Text="Original recovery verified";return;}
            } catch {status.Text="Recovery did not complete. Keep the protected vaults and Fire connected for investigation. No other profile is intentionally modified.";}
            finally {if(child!=null){child.Dispose();child=null;}phrase.Enabled=true;repeat.Enabled=true;}
            action.Enabled=true;
        }
    }
}
