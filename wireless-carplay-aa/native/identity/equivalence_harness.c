/* ARM host harness: serialize the same EV contribution used by the former EV Routing owner. */
#include "identity.c"
void *dlopen(const char *p,int f){(void)p;(void)f;return 0;}
void *dlsym(void *h,const char *s){(void)h;(void)s;return 0;}
void *memcpy(void *d,const void *s,u32 n){char *a=d;const char *b=s;while(n--)*a++=*b++;return d;}
void *__aeabi_memcpy(void *d,const void *s,u32 n){char *a=d;const char *b=s;while(n--)*a++=*b++;return d;}
void *__aeabi_memcpy4(void *d,const void *s,u32 n){return __aeabi_memcpy(d,s,n);}

char output[5][1024];
int result;
static u32 at,value=42,mailbox,slot;
static Param root[24],/* [3],[4]: messages sent (6) / received (7), stock lists aa00 a101 / a100 */
    stock_info[5],stock_status[13],stock_wireless[2];
static void put(const char *s){while(*s && at<sizeof(output[0])-1)output[slot][at++]=*s++;output[slot][at]=0;}
static void num(u32 v){
    static const u32 powers[]={1000000000,100000000,10000000,1000000,100000,10000,1000,100,10,1};int started=0;
    for(u32 i=0;i<10;i++){u32 digit=0;while(v>=powers[i]){v-=powers[i];digit++;}if(digit || started || i==9){output[slot][at++]=(char)('0'+digit);started=1;}}output[slot][at]=0;
}
static void *stock_lookup(u16 id,u16 type,u16 *n,void *key,int *more){(void)id;(void)type;(void)n;(void)key;if(more)*more=0;return &value;}
static char wireless_name[]="stock";
static void *wireless_values(u16 id,u16 type,u16 *n,void *key,int *more){
    (void)type;(void)n;(void)key;if(more)*more=0;return id==1?(void*)wireless_name:(void*)&value;
}
static void *root_values(u16 id,u16 type,u16 *n,void *key,int *more){
    (void)type;(void)n;(void)key;if(more)*more=0;
    if(id==20 || id==21)return (void*)stock_lookup;if(id==24)return (void*)wireless_values;return &value;
}
static const Param *stock_wireless_children(u16 id,u16 type,u16 *count,void *key,int *more){
    (void)id;(void)type;(void)key;if(more)*more=0;*count=2;return stock_wireless;
}
static void walk(const Param *table,u32 count,Lookup lookup,u16 group){
    for(u32 i=0;i<count;i++){
        const Param *p=&table[i];if(!p->used)continue;
        if(p->type==13){u16 n=0;int more=0;Children children=(Children)p->children;const Param *items=children(p->id,p->type,&n,0,&more);Lookup sub=(Lookup)lookup(p->id,p->type,&n,0,&more);put("[");num(p->id);put(":");walk(items,n,sub,p->id);put("]");continue;}
        if(p->type==11){
            Blob blob=(Blob)p->length;unsigned char b[16];int need=blob(0,0,p->id,0,0),got=blob(b,sizeof b,p->id,0,0);
            num(group);put(".");num(p->id);put(need==got?"=":"=size-mismatch");
            for(int k=0;k<got;k++){char hex[3]={"0123456789abcdef"[b[k]>>4],"0123456789abcdef"[b[k]&15],0};put(hex);}
            put(";");continue;
        }
        if(p->init)((void (*)(u16,u16,u32,void*))p->init)(p->id,p->type,0,0);
        u16 n=0;int more=0;void *v=lookup(p->id,p->type,&n,0,&more);num(group);put(".");num(p->id);put("=");
        if(p->type==10)put((const char*)v);else if(p->type==12)put("");else num(*(u32*)v);put(";");
    }
}
static u32 build(u32 h,u32 s,u32 a,u32 b,u32 cmd,void *table,u32 count,const char *name,Lookup lookup){
    (void)h;(void)s;(void)a;(void)b;(void)cmd;(void)name;at=0;output[slot][0]=0;walk(table,count,lookup,0);return 1;
}
static int mutex(void *p){(void)p;return 0;}
static int protect(void *p,u32 n,int flags){(void)p;(void)n;(void)flags;return 0;}
static int fake_blob(unsigned char *b,int cap,u32 id,u32 x,u32 y){
    (void)x;(void)y;static const unsigned char sent[4]={0xaa,0x00,0xa1,0x01},recv[2]={0xa1,0x00};
    const unsigned char *src=id==6?sent:recv;int n=id==6?4:2;
    if(!b)return n;if(cap<n)return -1;for(int i=0;i<n;i++)b[i]=src[i];return n;
}
/* fake dispatcher table and packet functions */
static Handler fake_handlers[45];
static u32 fake_packet[5],sent_len,sent_link,sent_session;
static unsigned char sent_bytes[64],heap[64];
static void *fake_packet_create(u32 link,u32 session){fake_packet[0]=link;fake_packet[3]=session;fake_packet[1]=fake_packet[2]=0;return fake_packet;}
static void fake_packet_destroy(void *p){(void)p;}
static void *fake_malloc(u32 n,const char *f,u32 l){(void)f;(void)l;return n<=sizeof heap?heap:0;}
static int fake_send(void *p){
    u32 *k=p;sent_link=k[0];sent_session=k[3];sent_len=k[2];
    for(u32 i=0;i<sent_len && i<sizeof sent_bytes;i++)sent_bytes[i]=((unsigned char*)k[1])[i];return 1;
}
static int start_ok=1;
static void expect(int ok){start_ok&=ok;}
static void semihost(u32 operation,const void *argument);
int test_main(void){
    root[0]=parameter(20,13);root[0].children=(u32)identity_children;
    root[1]=parameter(21,13);root[1].children=(u32)identity_children;
    root[0].used=root[1].used=0;
    root[2]=parameter(24,13);root[2].children=(u32)stock_wireless_children;
    root[3]=parameter(6,11);root[4]=parameter(7,11);root[3].length=root[4].length=(u32)fake_blob;
    for(u32 i=0;i<45;i++)fake_handlers[i].id=0x1000+i;
    fake_handlers[32].id=0x5202;fake_handlers[33].id=0x5202;fake_handlers[33].notify=0xdead;fake_handlers[33].reply=0xbeef;
    handlers=fake_handlers;packet_create=fake_packet_create;packet_destroy=fake_packet_destroy;session_malloc=fake_malloc;send_packet=fake_send;
    static const unsigned char msg[14]={0x40,0x40,0x00,0x0e,0x43,0x01,0x00,0x08,0x00,0x02,0x00,0x00,0x1b,0x58};
    static const unsigned char bad[6]={0x40,0x40,0x00,0x09,0x43,0x01},offer[6]={0x00,0x06,0x01,0x00,0x01,0x01};
    static const u16 info_ids[5]={0,1,2,6,8};
    for(u32 i=0;i<5;i++)stock_info[i]=parameter(info_ids[i],(info_ids[i]==6 || info_ids[i]==8)?10:8);
    for(u32 i=0;i<13;i++){stock_status[i]=parameter((u16)i,6);stock_status[i].used=0;}
    stock_wireless[0]=parameter(0,5);stock_wireless[1]=parameter(1,10);
    root_table=root;info_table=stock_info;status_table=stock_status;
    root_lookup=root_values;info_lookup=stock_lookup;status_lookup=stock_lookup;wireless_lookup=wireless_values;raw_builder=build;
    lock_mutex=mutex;unlock_mutex=mutex;protect_page=protect;hook_mailbox=&mailbox;
    result=configure("Kia EV6",7,2,0,235000,2,10900,"",0);slot=0;
    expect(start_session(msg,14)==-12 && fake_handlers[33].id==0x5202);   /* no theme registered: refused, table untouched */
    identity_builder(0,0,0,0,0x1d01,root,24,"identity",root_values);
    result|=configure("Kia EV6",7,2,0,235000,2,10900,"THEME1:985:19.0",15);slot=1;
    identity_builder(0,0,0,0,0x1d01,root,24,"identity",root_values);
    result|=configure("",0,-1,-1,0,-1,0,"THEME1:985:19.0",15);slot=2;
    identity_builder(0,0,0,0,0x1d01,root,24,"identity",root_values);
    /* CarPlayStartSession: theme registered, then armed */
    start_notify(1,2,offer,6);expect(sent_len==0 && start_status(2)==-1);   /* not armed: nothing sent */
    expect(start_session(bad,6)==-12);                                       /* length field wrong: refused */
    expect(start_session(msg,14)==0);
    expect(fake_handlers[33].id==0x4300 && fake_handlers[33].notify==(u32)start_notify && !fake_handlers[33].reply);
    expect(fake_handlers[32].id==0x5202 && !fake_handlers[32].notify);       /* the live 0x5202 entry untouched */
    slot=3;identity_builder(0,0,0,0,0x1d01,root,24,"identity",root_values);
    start_notify(0x7777,9,offer,6);
    int same=sent_len==14;for(u32 i=0;i<14;i++)same&=sent_bytes[i]==msg[i];
    expect(same && sent_link==0x7777 && sent_session==9);                    /* exactly the armed bytes on its link and session */
    expect(start_status(0)==2 && start_status(1)==1 && start_status(3)==6 && start_status(16+2)==1);
    /* theme removed: stock lists again, no answer */
    result|=configure("Kia EV6",7,2,0,235000,2,10900,"",0);slot=4;
    identity_builder(0,0,0,0,0x1d01,root,24,"identity",root_values);
    sent_len=0;start_notify(0x7777,9,offer,6);expect(sent_len==0);
    return 0;
}
static const char expected_vehicle[]="[20:20.0=42;20.1=42;20.2=2;20.6=Kia EV6;20.8=Kia EV6;20.11=0;20.11=2;20.12=235000;20.14=10900;][21:21.3=42;21.6=42;21.11=42;21.21=;21.30=;][24:24.0=42;24.1=stock;]0.6=aa00a101;0.7=a100;";
static const char expected_both[]="[20:20.0=42;20.1=42;20.2=2;20.6=Kia EV6;20.8=Kia EV6;20.11=0;20.11=2;20.12=235000;20.14=10900;][21:21.3=42;21.6=42;21.11=42;21.21=;21.30=;][24:24.0=42;24.1=stock;24.5=;24.6=THEME1:985:19.0;]0.6=aa00a101;0.7=a100;";
static const char expected_theme[]="[24:24.0=42;24.1=stock;24.5=;24.6=THEME1:985:19.0;]0.6=aa00a101;0.7=a100;";
static const char expected_start[]="[24:24.0=42;24.1=stock;24.5=;24.6=THEME1:985:19.0;]0.6=aa00a1014301;0.7=a1004300;";
static const char pass[]="PASS Wireless serializer output is byte-for-byte equivalent to the former EV Routing serializer\n";
static const char fail[]="FAIL Wireless serializer output differs from the former EV Routing serializer\n";
static const char start_pass[]="PASS CarPlayStartSession: off without a theme, 0x4301/0x4300 listed and answered when armed, stock again after removal\n";
static const char start_fail[]="FAIL CarPlayStartSession\n";
static const char start[]="Running ARM CarPlay identity comparison\n";
static int same(const char *a,const char *b){while(*a && *a==*b){a++;b++;}return *a==*b;}
static void semihost(u32 operation,const void *argument){
    register u32 r0 __asm__("r0")=operation;register const void *r1 __asm__("r1")=argument;
    __asm__ volatile("svc 0x123456"::"r"(r0),"r"(r1):"memory");
}
void run(void){
    semihost(4,start);test_main();int ok=result==0 && same(output[0],expected_vehicle) && same(output[1],expected_both) && same(output[2],expected_theme);
    if(!ok){semihost(4,output[0]);semihost(4,"\n");semihost(4,output[1]);semihost(4,"\n");semihost(4,output[2]);semihost(4,"\n");}
    semihost(4,ok?pass:fail);
    int started=start_ok && same(output[3],expected_start) && same(output[4],expected_vehicle);
    if(!started){semihost(4,output[3]);semihost(4,"\n");semihost(4,output[4]);semihost(4,"\n");}
    semihost(4,started?start_pass:start_fail);ok&=started;
    u32 status[2]={0x20026,ok?0:1};semihost(0x20,status);for(;;){}
}
__attribute__((naked)) void _start(void){__asm__ volatile("mov sp, #0x01000000\nb run");}
