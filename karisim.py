"""ATC ile eğitilmiş Parakeet ile NVIDIA'nın ilk hâlini ağırlık ortalamasıyla karıştırır. Kullanım: karisim.py ORAN cikti.nemo"""
import sys
import torch
from torch_jit_compat import restore_torch_jit_script
restore_torch_jit_script(torch)
from huggingface_hub import hf_hub_download
import nemo.collections.asr as A

oran = float(sys.argv[1])
atc = A.models.ASRModel.restore_from(hf_hub_download("qenneth/parakeet-tdt-0.6b-v3-finetuned-for-ATC",
        "parakeet-tdt-0.6b-v3-finetuned-for-ATC.nemo"), map_location="cpu")
if oran < 1:
    ilk = A.models.ASRModel.from_pretrained("nvidia/parakeet-tdt-0.6b-v3", map_location="cpu")
    assert list(atc.joint.vocabulary) == list(ilk.joint.vocabulary)
    b = ilk.state_dict()
    atc.load_state_dict({k: (oran * v + (1 - oran) * b[k] if v.is_floating_point() else v) for k, v in atc.state_dict().items()})
atc.save_to(sys.argv[2])
