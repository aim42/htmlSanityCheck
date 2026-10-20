# Manual Installation for Local Web Development

If you want to quickly validate a local web project using an IDE like Visual Studio Code, you can run HTML Sanity Check as a standalone tool. Follow these steps:

**1. Download the distribution:** 
Go to the official GitHub Releases page and download the packaged file `hsc-2.0.0-rc4.zip` (or the latest available version).
Link: https://github.com/aim42/htmlSanityCheck/releases

![GitHub Releases - Available Files](images/image1.png)

**2. Extract into your workspace:** 
Unzip the contents of the downloaded `.zip` file directly into the root directory of your local web project.

![Windows File Explorer - Extracted Files](images/image2.png)

**3. Run the analyzer from your environment:** 
Open your integrated terminal (for example, the Visual Studio Code terminal navigated to your project's path) and execute the script matching your operating system:
*   **Windows:** Run `hsc.bat`
*   **Linux/macOS:** Run `./hsc`

![Terminal executing tests and generating report](images/image3.png)

**4. View the results:** 
Once the processing is complete, the framework will automatically generate an output folder (e.g., `reporte-calidad`). Simply open the `index.html` file located inside this folder in any web browser to review the detailed report containing the detected anomalies.

![Generated Quality Report Directory](images/image4.png)

![HTML Sanity Check Report Visualization](images/image5.png)