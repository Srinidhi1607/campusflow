import { spawnSync, spawn } from 'node:child_process';
import { fileURLToPath } from 'node:url';
const root=fileURLToPath(new URL('../',import.meta.url));
const mode=process.argv[2]||'dev';
const cli=(path)=>fileURLToPath(new URL('../node_modules/'+path,import.meta.url));
if(mode==='build'){
 const check=spawnSync(process.execPath,[cli('typescript/bin/tsc'),'-b'],{cwd:root,stdio:'inherit'});
 if(check.status!==0)process.exit(check.status||1);
}
const args=mode==='build'?['build']:mode==='preview'?['preview','--host','127.0.0.1']:['--host','127.0.0.1'];
const child=spawn(process.execPath,[cli('vite/bin/vite.js'),...args],{cwd:root,stdio:'inherit'});
child.on('exit',code=>process.exit(code||0));
for(const signal of ['SIGINT','SIGTERM'])process.on(signal,()=>child.kill(signal));
