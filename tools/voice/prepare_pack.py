"""Download INT8 graphs and gate the pack on actual sherpa decoding before publishing."""
import argparse, json, pathlib, tempfile, zipfile
import numpy as np
import sherpa_onnx
import cmvn
from huggingface_hub import snapshot_download
p=argparse.ArgumentParser(); p.add_argument('output',type=pathlib.Path); a=p.parse_args()
root=pathlib.Path(snapshot_download('abdissa-png/amharic-asr-small',allow_patterns=['zipformer_s_leyu/onnx/*int8*','zipformer_s_leyu/tokenizer.json','*cmvn*']))/'zipformer_s_leyu'
stats=sorted(x for x in root.rglob('*cmvn*') if x.suffix in ('.pt','.npz','.json')) or sorted(x for x in root.parent.rglob('*cmvn*') if x.suffix in ('.pt','.npz','.json'))
if len(stats)!=1:
    from huggingface_hub import list_repo_files
    raise SystemExit(f'Need exactly one CMVN file, found {stats}. Files in the model repo: {list_repo_files("abdissa-png/amharic-asr-small")}')
print('CMVN:',stats[0])
files={}
for kind in ('encoder','decoder','joiner'):
    matches=list((root/'onnx').glob(f'*{kind}*int8*.onnx'))
    if len(matches)!=1: raise SystemExit(f'Cannot uniquely identify {kind}: {matches}')
    files[kind]=matches[0]
tok=json.loads((root/'tokenizer.json').read_text(encoding='utf8'))
raw=tok.get('tokens')
if not isinstance(raw,list) or not all(isinstance(t,str) for t in raw):
    raise SystemExit('Expected ordered character tokenizer')
if len(raw)!=320 or raw[:4]!=['<blank>','<unk>','<pad>',' ']:
    raise SystemExit('Unexpected tokenizer layout')
# Use a visible word boundary marker in the whitespace-delimited symbol table.
vocab={('▁' if t==' ' else t):i for i,t in enumerate(raw)}
if len(vocab)!=len(raw) or any(not k or any(c.isspace() for c in k) for k in vocab):
    raise SystemExit('Invalid or duplicate token')
print(f'Converted {len(vocab)} tokens; space ID: {vocab["▁"]}')
with tempfile.TemporaryDirectory() as tmp:
    encoder=pathlib.Path(tmp)/'encoder_cmvn.onnx'
    cmvn.add_to_encoder(files['encoder'],encoder,*cmvn.load_stats(stats[0]))
    files={'encoder_cmvn':encoder,'decoder':files['decoder'],'joiner':files['joiner']}
    tokens=pathlib.Path(tmp)/'tokens.txt'; tokens.write_text(''.join(f'{k} {v}\n' for k,v in sorted(vocab.items(),key=lambda x:x[1])),encoding='utf8')
    rec=sherpa_onnx.OnlineRecognizer.from_transducer(encoder=str(files['encoder_cmvn']),decoder=str(files['decoder']),joiner=str(files['joiner']),tokens=str(tokens),num_threads=2,model_type='zipformer2')
    stream=rec.create_stream()
    stream.accept_waveform(16000,np.zeros(48000,dtype=np.float32)); stream.input_finished()
    while rec.is_ready(stream): rec.decode_stream(stream)
    print('Smoke test:',rec.get_result(stream))
    a.output.parent.mkdir(parents=True,exist_ok=True)
    with zipfile.ZipFile(a.output,'w',zipfile.ZIP_DEFLATED) as z:
        for k,v in files.items(): z.write(v,k+'.onnx')
        z.write(tokens,'tokens.txt')
    print('Pack bytes:',a.output.stat().st_size)
