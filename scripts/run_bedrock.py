# /// script
# requires-python = ">=3.10"
# dependencies = ["aws-bedrock-token-generator==1.1.0", "boto3[crt]==1.45.8"]
# ///
"""Run a local Twiggy build with a temporary Bedrock key from the AWS CLI login."""

import os
import subprocess
from datetime import timedelta
from pathlib import Path

from aws_bedrock_token_generator import provide_token


def main():
    backend = Path(__file__).resolve().parents[1] / "backend"
    jars = list((backend / "target").glob("twiggy-*.jar"))
    if len(jars) != 1:
        raise SystemExit("Build one executable JAR in backend/ with the Maven wrapper first.")

    os.environ.setdefault("AWS_PROFILE", "twiggy")
    region = "us-east-1"
    key = provide_token(region=region, expiry=timedelta(minutes=45))
    env = dict(
        os.environ,
        SERVER_ADDRESS="127.0.0.1",
        LLM_BASE_URL=f"https://bedrock-runtime.{region}.amazonaws.com/openai/v1",
        LLM_API_KEY=key,
        LLM_MODEL="openai.gpt-oss-120b-1:0",
        LLM_PRICE_INPUT_PER_M="0.15",
        LLM_PRICE_OUTPUT_PER_M="0.60",
    )
    return subprocess.call(["java", "-jar", str(jars[0])], cwd=backend, env=env)


if __name__ == "__main__":
    raise SystemExit(main())
