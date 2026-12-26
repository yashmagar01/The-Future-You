// download-model.js - Run once to pre-download the emotion model used by server.js
async function downloadModel() {
  const modelId = 'MicahB/emotion_text_classifier';
  console.log('Downloading emotion model... This may take a few minutes.');
  console.log(`Model: ${modelId}`);

  try {
    const { pipeline } = await import('@xenova/transformers');
    const classifier = await pipeline('text-classification', modelId, { quantized: true });

    const result = await classifier('Hello, I am happy today!', { topk: null });
    console.log('\nModel downloaded and working!');
    console.log('Test result:', result);
    console.log('\nModel cached at: ~/.cache/huggingface/');
  } catch (error) {
    console.error('\nFailed to download model:', error.message);
    console.log('\nTroubleshooting:');
    console.log('1. Check your internet connection');
    console.log('2. Temporarily disable Windows Firewall/Defender');
    console.log('3. If using VPN, try disconnecting');
    process.exitCode = 1;
  }
}

downloadModel();
