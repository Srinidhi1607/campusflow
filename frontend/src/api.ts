export type User={id:string;name:string;email:string;role:'STUDENT'|'RECRUITER'|'OFFICER';company:string;department:string;cgpa:number;graduationYear:number;backlogs:number;skills:string;bio:string;resumeUrl:string};
export type Job={id:string;title:string;company:string;location:string;kind:string;workMode:string;compensation:string;description:string;skills:string;minCgpa:number;maxBacklogs:number;departments:string;graduationYear:number;deadline:string;status:string;saved:boolean;applied:boolean;eligibility:string[]};
export type Application={id:string;title:string;company:string;status:string;studentName:string;studentEmail:string;createdAt:string;coverNote:string;profileSnapshot:string;events:{status:string;note:string;createdAt:string}[]};
export type Interview={id:string;applicationId:string;title:string;company:string;studentName:string;startsAt:string;endsAt:string;location:string;note:string;cancelled:boolean};
export type Stats={applications:number;offers:number;interviews:number;opportunities:number;stages:{status:string;total:number}[];generatedAt:string};
export type Jobs={items:Job[];total:number;page:number;pageSize:number};
const base=(import.meta as unknown as {env:Record<string,string>}).env.VITE_API_URL||'';
let token=sessionStorage.getItem('campusflow-token')||'';
export function setToken(value:string){token=value;if(value)sessionStorage.setItem('campusflow-token',value);else sessionStorage.removeItem('campusflow-token');}
export function hasToken(){return !!token;}
export async function api<T>(path:string,method='GET',body?:unknown):Promise<T>{
 const response=await fetch(`${base}/api${path}`,{method,headers:{...(body!==undefined?{'Content-Type':'application/json'}:{}),...(token?{Authorization:`Bearer ${token}`}:{})},...(body!==undefined?{body:JSON.stringify(body)}:{})});
 const data=await response.json().catch(()=>({message:'The server is unavailable. Please try again.'}));
 if(!response.ok){if(response.status===401&&hasToken()){setToken('');window.dispatchEvent(new Event('session-expired'));}throw new Error(data.message||`Request failed (${response.status})`);}
 return data;
}
