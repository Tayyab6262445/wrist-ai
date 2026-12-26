import java.io.*;import java.util.*;import java.util.jar.*;import org.objectweb.asm.*;import org.objectweb.asm.tree.*;
public class Xform{public static void main(String[] a)throws Exception{
 Set<String> open=new HashSet<>(Arrays.asList("android/content/Context","android/telephony/TelephonyManager","android/content/pm/PackageManager","android/speech/tts/UtteranceProgressListener"));
 JarFile j=new JarFile(a[0]);JarOutputStream o=new JarOutputStream(new FileOutputStream(a[1]));
 for(JarEntry e:Collections.list(j.entries())){if(!e.getName().endsWith(".class")||e.getName().startsWith("java/")||e.getName().startsWith("org/json"))continue;
  ClassNode c=new ClassNode();new ClassReader(j.getInputStream(e)).accept(c,ClassReader.SKIP_FRAMES|ClassReader.SKIP_DEBUG);c.version=Opcodes.V1_8;
  if(open.contains(c.name))c.access&=~Opcodes.ACC_ABSTRACT;
  for(MethodNode m:(List<MethodNode>)c.methods){boolean st=(m.access&Opcodes.ACC_STATIC)!=0;
   if((m.access&Opcodes.ACC_ABSTRACT)!=0){if(!open.contains(c.name))continue;m.access&=~Opcodes.ACC_ABSTRACT;}
   else if((m.access&Opcodes.ACC_NATIVE)!=0)m.access&=~Opcodes.ACC_NATIVE;
   if((m.access&Opcodes.ACC_ABSTRACT)==0&&m.instructions.size()>0){boolean st2=false;for(AbstractInsnNode q=m.instructions.getFirst();q!=null;q=q.getNext())if(q.getOpcode()==Opcodes.ATHROW)st2=true;if(!st2)continue;}
   InsnList n=new InsnList();if(m.name.equals("<init>"))for(AbstractInsnNode q=m.instructions.getFirst();q!=null;){AbstractInsnNode z=q.getNext();if(q.getOpcode()==Opcodes.NEW&&((TypeInsnNode)q).desc.equals("java/lang/RuntimeException"))break;m.instructions.remove(q);n.add(q);q=z;}
   if(m.name.equals("<clinit>")){boolean stub=false;for(AbstractInsnNode q=m.instructions.getFirst();q!=null;q=q.getNext())if(q.getOpcode()==Opcodes.ATHROW)stub=true;if(!stub)continue;
     for(AbstractInsnNode q=m.instructions.getFirst();q!=null;){AbstractInsnNode z=q.getNext();if(q.getOpcode()==Opcodes.NEW&&((TypeInsnNode)q).desc.equals("java/lang/RuntimeException"))break;m.instructions.remove(q);n.add(q);q=z;}}
   Type r=Type.getReturnType(m.desc);
   if(r.getSort()==Type.VOID)n.add(new InsnNode(Opcodes.RETURN));
   else if(r.getSort()==Type.OBJECT&&!st&&r.getInternalName().equals(c.name)){n.add(new VarInsnNode(Opcodes.ALOAD,0));n.add(new InsnNode(Opcodes.ARETURN));}
   else if(r.getDescriptor().equals("Ljava/lang/String;")){n.add(new LdcInsnNode(""));n.add(new InsnNode(Opcodes.ARETURN));}
   else if(r.getSort()>=Type.ARRAY){n.add(new InsnNode(Opcodes.ACONST_NULL));n.add(new InsnNode(Opcodes.ARETURN));}
   else{int k=r.getSort();n.add(new InsnNode(k==Type.LONG?Opcodes.LCONST_0:k==Type.FLOAT?Opcodes.FCONST_0:k==Type.DOUBLE?Opcodes.DCONST_0:Opcodes.ICONST_0));n.add(new InsnNode(r.getOpcode(Opcodes.IRETURN)));}
   m.instructions=n;m.tryCatchBlocks=new ArrayList<>();m.localVariables=null;}
  if(c.name.equals("android/content/Context")){MethodNode m=new MethodNode(Opcodes.ACC_PUBLIC,"startForegroundService","(Landroid/content/Intent;)Landroid/content/ComponentName;",null,null);m.instructions.add(new InsnNode(Opcodes.ACONST_NULL));m.instructions.add(new InsnNode(Opcodes.ARETURN));((List<MethodNode>)c.methods).add(m);}
  ClassWriter w=new ClassWriter(ClassWriter.COMPUTE_MAXS);c.accept(w);o.putNextEntry(new JarEntry(c.name+".class"));o.write(w.toByteArray());}
 o.close();}}
