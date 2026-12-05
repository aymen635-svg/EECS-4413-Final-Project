# Cloud Deployment (Oracle Cloud Always Free)

The whole stack (app, PostgreSQL, RabbitMQ, plus Caddy for HTTPS) runs on one free Oracle Cloud VM
using the same `docker-compose.yml` as local development, plus the production overrides in
`deploy/docker-compose.prod.yml`.

```
Internet ──HTTPS 443──▶ Caddy ──▶ app:8080 ──▶ db:5432
                         (Let's Encrypt cert)   └──▶ broker:5672
```

Only Caddy is reachable from the internet. The app, database and broker are only visible inside the
Docker network.

| File | Purpose |
|---|---|
| `docker-compose.prod.yml` | Adds Caddy; hides app/db/broker ports; Secure session cookie |
| `Caddyfile` | Reverse proxy, automatic HTTPS, security headers |
| `setup-vm.sh` | One-time VM setup: Docker, firewall, `.env` with random passwords |
| `deploy.sh` | Pull latest code, rebuild, start, wait for health check |

**Public address:** `https://<public-ip-with-dashes>.sslip.io` (e.g. `https://140-238-1-2.sslip.io`).
[sslip.io](https://sslip.io) is a free DNS service that maps that name to the IP, so we get a real
HTTPS certificate without buying a domain.

---

## 1. Create the VM (Oracle Cloud console)

1. Sign up at <https://cloud.oracle.com> (Free Tier). A credit card is needed for verification;
   Always Free resources are not charged. **Home region:** pick Canada Southeast (Toronto) or
   Montreal. It can't be changed later, and Always Free resources only exist there.
2. **Compute → Instances → Create instance.** Anything not listed below: leave the default.

   **Basic information**
   - **Name:** `laundromat`. **Compartment:** the default (root).
   - **Placement:** default availability domain (Toronto has only one), capacity type *On-demand*.
   - **Image and shape → Change shape:** *Virtual machine* → **Ampere** → `VM.Standard.A1.Flex`,
     **OCPUs 1, Memory 6 GB** is enough (the stack uses < 2 GB; up to 4 OCPU / 24 GB is free if
     available). It must say *Always Free-eligible*.
   - **Change image:** **Canonical Ubuntu 24.04**, the regular one, not "Minimal". The ARM (aarch64)
     build is picked automatically for the Ampere shape.
   - Advanced options: leave as is.

   **Security**
   - Shielded instance and confidential computing: leave **off**.

   **Networking**
   - **Primary network:** *Create new virtual cloud network* (name can stay the default).
   - **Subnet:** *Create new public subnet* (default CIDR is fine).
   - **Automatically assign public IPv4 address:** **ON**. Without it the site can't be reached.
   - *If the subnet can't be selected* (so private/public IPv4 can't be assigned): create the network
     separately. In a new tab go to **Networking → Virtual cloud networks → Start VCN Wizard →
     "Create VCN with Internet Connectivity"**, name it `laundromat-vcn`, keep the default CIDRs
     (VCN `10.0.0.0/16`, public subnet `10.0.0.0/24`, private subnet `10.0.1.0/24`), then **Create**.
     Back in the instance form choose *Select existing virtual cloud network* → `laundromat-vcn` and
     *Select existing subnet* → the **public** subnet. A subnet CIDR must lie inside the VCN CIDR.
   - IPv6: off.
   - **Add SSH keys:** *Generate a key pair for me* → **Save private key** (and public key).
     Store it e.g. as `C:\Users\<you>\.ssh\laundromat.key`. **It can't be downloaded again later.**
     (Some console versions show SSH keys under *Security* instead.)

   **Storage**
   - **Boot volume:** default size (~47 GB) is fine (Always Free includes 200 GB in total).
     Leave in-transit encryption on and "use your own key" off.
   - **Block volumes:** don't add any.

   **Review**
   - Check: shape `VM.Standard.A1.Flex` (Always Free-eligible), Ubuntu 24.04, public IPv4 = yes,
     private key saved. Then **Create**.
   - **"Out of capacity for shape VM.Standard.A1.Flex"** is common for free ARM VMs and is not a
     configuration error. Toronto has a single availability domain, so:
     1. Retry over the day (early morning/late night often works); leave the fault domain unset.
     2. If it keeps failing, **upgrade the account to Pay As You Go** (Billing & Cost Management →
        Upgrade and Manage Payment). Paid accounts get priority for A1 capacity, and Always Free
        resources stay free. Add a **$1 budget alert** (Billing → Budgets) as a safety net.
     3. Don't use `VM.Standard.E2.1.Micro`. 1 GB of RAM is too small for this stack.
3. Wait until the state is **Running** (1–2 min) and copy the **Public IP address** from the
   instance page.

## 2. Open ports 80 and 443 (Oracle network firewall)

Instance page → **Primary VNIC → Subnet → Security Lists → Default Security List → Add Ingress Rules**:

| Source CIDR | IP protocol | Destination port |
|---|---|---|
| `0.0.0.0/0` | TCP | `80` |
| `0.0.0.0/0` | TCP | `443` |
| `0.0.0.0/0` | UDP | `443` (optional, HTTP/3) |

(Port 22 for SSH is already open. The VM's own firewall is opened by `setup-vm.sh`.)

## 3. Connect over SSH

From PowerShell on your computer:

```powershell
ssh -i C:\path\to\ssh-key.key ubuntu@<public-ip>
```

If SSH complains the key has "bad permissions", run this once:
`icacls C:\path\to\ssh-key.key /inheritance:r /grant:r "$($env:USERNAME):(R)"`

## 4. Install and deploy (on the VM)

```bash
git clone https://github.com/aymen635-svg/EECS-4413-Final-Project.git laundromat
cd laundromat
bash deploy/setup-vm.sh      # Docker, firewall, .env with random passwords
exit                         # log out so the docker group applies
```

If the repository is **private**, clone with a read-only GitHub fine-grained personal access token
(`https://<token>@github.com/...`) or add the VM's SSH key as a **deploy key** in the repo settings.

SSH back in, then:

```bash
cd laundromat
bash deploy/deploy.sh        # deploys the main branch; or: bash deploy/deploy.sh <branch>
```

The first build takes a few minutes. When it finishes it prints the public URL. Open it in a
browser; Caddy fetches the HTTPS certificate on the first request (this can take ~30 seconds).

Admin login: `admin@laundromat.com` and the password from `grep ADMIN_PASSWORD .env` (on the VM).
Share it with the TA privately, never in the repo.

## 5. Redeploy after changes are merged

From your own computer:

```powershell
ssh -i C:\path\to\ssh-key.key ubuntu@<public-ip> "cd ~/laundromat && bash deploy/deploy.sh"
```

Data (database, broker, certificates) lives in Docker volumes and survives redeploys.

---

## Operations

Run these on the VM, from `~/laundromat`:

```bash
C="docker compose -f docker-compose.yml -f deploy/docker-compose.prod.yml"
$C ps                    # status and health of every service
$C logs -f app           # application logs
$C logs caddy            # HTTPS/certificate problems
$C restart app
$C down                  # stop everything (data kept)
```

## Troubleshooting

| Symptom | Fix |
|---|---|
| Browser can't connect at all | Ingress rules for 80/443 missing (step 2), or `setup-vm.sh` not run |
| Certificate error / Caddy logs show ACME failures | Port 80 must be reachable for Let's Encrypt; check step 2 and that `DOMAIN` in `.env` matches the public IP |
| `permission denied ... docker.sock` | Log out and back in after `setup-vm.sh` |
| App unhealthy | `$C logs app`; usually a wrong DB password in `.env` after the volume was already created |
| VM stopped by Oracle | Idle Always Free VMs can be reclaimed; upgrading the account to Pay As You Go prevents this (Always Free resources stay free) |
