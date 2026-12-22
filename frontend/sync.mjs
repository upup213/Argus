import { readFileSync, writeFileSync, mkdirSync, readdirSync, unlinkSync } from "node:fs";
import { join } from "node:path";
const root = join(import.meta.dirname, "../src/main/resources/static");
const dist = join(import.meta.dirname, "dist");
const folder = "vendor/workspace";
const index = readFileSync(join(dist,"index.html"),"utf8");
const files = readdirSync(join(dist,folder)).filter(name=>index.includes(name));
for(const file of files.slice()){
  if(file.endsWith(".js")){
    const js=readFileSync(join(dist,folder,file),"utf8");
    for(const chunk of readdirSync(join(dist,folder))) if(js.includes(chunk)&&!files.includes(chunk)) files.push(chunk)
  }
}
if(!files.some(f=>f.startsWith("Topology-"))||files.length<3) throw Error("Build first");
mkdirSync(join(root,folder),{recursive:true});
for(const file of files) writeFileSync(join(root,folder,file),readFileSync(join(dist,folder,file)))
writeFileSync(join(root,"index.html"), index);
for(const old of readdirSync(join(root,folder))){
  if(!files.includes(old)&&/^(Topology|index)-[\w-]+\.(js|css)$/.test(old))unlinkSync(join(root,folder,old))
}
console.log("Synced",files);
